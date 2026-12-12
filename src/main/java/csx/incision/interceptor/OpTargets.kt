package csx.incision.interceptor

import csx.incision.core.OpPlayer
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.UUID
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/** 运行时解析出的 Bukkit 玩家方法，以及带身份读取器的 NMS 方法。 */
internal class OpTargets
private constructor(val bukkit: Set<Method>, val native: Map<Method, (Any?) -> OpPlayer?>) {

    companion object {

        private val namedOperations = setOf("addOp", "removeOp", "op", "deop")

        /** 从 CraftServer 的实际包位置和玩家列表类型定位 OP 变更入口。 */
        fun discover(serverClass: Class<*>): OpTargets {
            val craftPackage = serverClass.`package`.name
            val loader = serverClass.classLoader
            val offline = Class.forName("$craftPackage.CraftOfflinePlayer", false, loader)
            val online = Class.forName("$craftPackage.entity.CraftPlayer", false, loader)
            val bukkit =
                setOf(
                    offline.getMethod("setOp", Boolean::class.javaPrimitiveType),
                    online.getMethod("setOp", Boolean::class.javaPrimitiveType),
                )

            // CraftServer 的返回类型固定了当前核心实际使用的玩家列表及其父类。
            val playerList = serverClass.getMethod("getHandle").returnType
            val types =
                generateSequence(playerList) { it.superclass }
                    .takeWhile { it.name.startsWith("net.minecraft.") }
                    .toList()
            val owners = types.mapTo(hashSetOf(), Type::getInternalName)
            val calls = bukkit.flatMapTo(hashSetOf()) { playerListCalls(it, owners) }
            val native = linkedMapOf<Method, (Any?) -> OpPlayer?>()
            for (type in types) {
                for (method in type.declaredMethods) {
                    if (
                        method.returnType != Void.TYPE ||
                            Modifier.isAbstract(method.modifiers) ||
                            Modifier.isStatic(method.modifiers)
                    ) {
                        continue
                    }
                    val signature = method.name + Type.getMethodDescriptor(method)
                    if (method.name !in namedOperations && signature !in calls) continue
                    val identityType = method.parameterTypes.firstOrNull() ?: continue
                    val reader = playerReader(identityType) ?: continue
                    native[method] = reader
                }
            }
            // 同一个操作可在专用列表和父类各声明一次，按签名核对方法种类。
            check(native.keys.distinctBy { it.name + Type.getMethodDescriptor(it) }.size >= 2) {
                "Could not find both native OP operations on ${playerList.name}"
            }
            return OpTargets(bukkit, native)
        }

        /** 读取 Bukkit setter 对玩家列表的实际调用签名，兼容混淆方法名。 */
        private fun playerListCalls(setter: Method, owners: Set<String>): Set<String> {
            val found = hashSetOf<String>()
            val ownerClass = setter.declaringClass
            val resource = "/${Type.getInternalName(ownerClass)}.class"
            val stream = ownerClass.getResourceAsStream(resource) ?: return found
            stream.use {
                ClassReader(it)
                    .accept(
                        object : ClassVisitor(Opcodes.ASM9) {
                            override fun visitMethod(
                                access: Int,
                                name: String,
                                descriptor: String,
                                signature: String?,
                                exceptions: Array<out String>?,
                            ): MethodVisitor? {
                                if (name != setter.name || descriptor != "(Z)V") return null
                                return object : MethodVisitor(Opcodes.ASM9) {
                                    override fun visitMethodInsn(
                                        opcode: Int,
                                        owner: String,
                                        name: String,
                                        descriptor: String,
                                        isInterface: Boolean,
                                    ) {
                                        if (owner in owners && descriptor.endsWith(")V")) {
                                            found += name + descriptor
                                        }
                                    }
                                }
                            }
                        },
                        ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                    )
            }
            return found
        }

        /** 注册时解析 GameProfile 或 NameAndId 的公开访问器，调用时读取身份。 */
        private fun playerReader(type: Class<*>): ((Any?) -> OpPlayer?)? {
            if (type.name != "com.mojang.authlib.GameProfile" && type.simpleName != "NameAndId")
                return null
            val accessors =
                type.methods.filter { it.parameterCount == 0 && !Modifier.isStatic(it.modifiers) }
            val ids = accessors.filter { it.returnType == UUID::class.java }
            // 混淆环境下只在 UUID 访问器唯一时按返回类型定位。
            val id =
                ids.firstOrNull { it.name == "id" || it.name == "getId" }
                    ?: ids.singleOrNull()
                    ?: return null
            val names =
                accessors.filter { it.returnType == String::class.java && it.name != "toString" }
            val name =
                names.firstOrNull { it.name == "name" || it.name == "getName" }
                    ?: names.singleOrNull()
            return { value ->
                if (value == null) {
                    null
                } else {
                    runCatching {
                            val uuid = id.invoke(value) as? UUID ?: return@runCatching null
                            OpPlayer(uuid, name?.invoke(value) as? String)
                        }
                        .getOrNull()
                }
            }
        }
    }
}
