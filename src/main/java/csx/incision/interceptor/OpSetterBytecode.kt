package csx.incision.interceptor

import java.lang.reflect.Method
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.IincInsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LookupSwitchInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TableSwitchInsnNode
import org.objectweb.asm.tree.VarInsnNode

/** 使用 setOp 的布尔参数区分混淆后的玩家列表方法。 */
internal class OpSetterBytecode(private val setter: Method, private val owners: Set<String>) {

    /** 保留字节码中的调用签名，只在两个布尔参数值能区分调用时标注操作。 */
    fun calls(): List<Pair<String, OpOperation?>> {
        val owner = setter.declaringClass
        val resource = "/${Type.getInternalName(owner)}.class"
        val method = MethodNode()
        owner.getResourceAsStream(resource)?.use {
            ClassReader(it)
                .accept(
                    object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ): MethodVisitor? =
                            method.takeIf { name == setter.name && descriptor == "(Z)V" }
                    },
                    ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                )
        }
        // 局部变量槽 1 保存实例方法的布尔参数，改写后无法再用它判断原始请求。
        val parameterUnchanged =
            method.instructions.none {
                (it is VarInsnNode &&
                    it.`var` == 1 &&
                    it.opcode in Opcodes.ISTORE..Opcodes.ASTORE) ||
                    (it is IincInsnNode && it.`var` == 1)
            }
        val grants = reachableCalls(method.instructions.first, true, parameterUnchanged)
        val revokes = reachableCalls(method.instructions.first, false, parameterUnchanged)
        return method.instructions.mapNotNull(::nativeSignature).distinct().map { signature ->
            val operation =
                when {
                    signature in grants && signature !in revokes -> OpOperation.GRANT
                    signature in revokes && signature !in grants -> OpOperation.REVOKE
                    else -> null
                }
            signature to operation
        }
    }

    /** 直接判断参数值时选择对应分支，其余条件保留所有常规控制流。 */
    private fun reachableCalls(
        first: AbstractInsnNode?,
        grant: Boolean,
        parameterUnchanged: Boolean,
    ): Set<String> {
        if (first == null) return emptySet()
        val pending = ArrayDeque<AbstractInsnNode>().apply { add(first) }
        val seen = hashSetOf<AbstractInsnNode>()
        val calls = hashSetOf<String>()
        while (pending.isNotEmpty()) {
            val instruction = pending.removeFirst()
            if (!seen.add(instruction)) continue
            nativeSignature(instruction)?.let(calls::add)
            when (instruction) {
                is JumpInsnNode -> {
                    val previous = instruction.previous as? VarInsnNode
                    val branchesOnParameter =
                        parameterUnchanged &&
                            previous?.opcode == Opcodes.ILOAD &&
                            previous.`var` == 1 &&
                            instruction.opcode in Opcodes.IFEQ..Opcodes.IFNE
                    if (!branchesOnParameter || grant == (instruction.opcode == Opcodes.IFNE)) {
                        pending.add(instruction.label)
                    }
                    if (
                        instruction.opcode != Opcodes.GOTO &&
                            (!branchesOnParameter || grant == (instruction.opcode == Opcodes.IFEQ))
                    ) {
                        instruction.next?.let(pending::add)
                    }
                }
                is LookupSwitchInsnNode -> {
                    pending.add(instruction.dflt)
                    pending.addAll(instruction.labels)
                }
                is TableSwitchInsnNode -> {
                    pending.add(instruction.dflt)
                    pending.addAll(instruction.labels)
                }
                else ->
                    if (
                        instruction.opcode !in Opcodes.IRETURN..Opcodes.RETURN &&
                            instruction.opcode != Opcodes.ATHROW
                    ) {
                        instruction.next?.let(pending::add)
                    }
            }
        }
        return calls
    }

    private fun nativeSignature(instruction: AbstractInsnNode): String? {
        val call = instruction as? MethodInsnNode ?: return null
        return (call.name + call.desc).takeIf { call.owner in owners && call.desc.endsWith(")V") }
    }
}
