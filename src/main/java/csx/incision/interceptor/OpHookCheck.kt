package csx.incision.interceptor

import java.lang.reflect.Method
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import taboolib.module.incision.api.MethodCoordinate
import taboolib.module.incision.api.Suture
import taboolib.module.incision.loader.Backend
import taboolib.module.incision.loader.InstrumentationBackend
import taboolib.module.incision.loader.JvmtiBackend
import taboolib.module.incision.runtime.AdviceKind
import taboolib.module.incision.runtime.TheatreDispatcher
import taboolib.module.incision.weaver.Scalpel

/** 检查目标方法的 SPLICE 入口及本插件的实际分派链。 */
internal object OpHookCheck {

    private const val BRIDGE = "io/izzel/incision/bridge/IncisionBridge"
    private const val DISPATCH_DESCRIPTOR =
        "(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"

    /** 每个声明类只重转换一次，为两个操作复用同一份检查结果。 */
    fun inspect(
        bukkit: Set<Method>,
        native: Map<Method, OpOperation?>,
        suture: Suture,
    ): List<OpHookStatus> {
        val backend = selectBackend()
        val failures = hashMapOf<Method, OpHookIssue>()
        for ((owner, methods) in (bukkit + native.keys).groupBy { it.declaringClass }) {
            if (backend == null) {
                methods.forEach {
                    failures[it] =
                        OpHookIssue(OpHookIssueCode.BACKEND_UNAVAILABLE, it.coordinate().signature)
                }
                continue
            }
            val result = runCatching { observe(backend, owner, methods) }
            val observation = result.getOrNull()
            if (observation == null) {
                val reason =
                    result.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }
                        ?: "重转换未能提供字节码"
                methods.forEach {
                    failures[it] =
                        OpHookIssue(
                            OpHookIssueCode.BYTECODE_UNAVAILABLE,
                            it.coordinate().signature,
                            reason,
                        )
                }
                continue
            }
            for (method in methods) {
                val coordinate = method.coordinate()
                val advice = TheatreDispatcher.findChain(coordinate)?.list().orEmpty()
                if (coordinate !in observation) {
                    failures[method] =
                        OpHookIssue(OpHookIssueCode.SPLICE_MISSING, coordinate.signature)
                } else if (
                    advice.none {
                        it.enabled &&
                            it.kind == AdviceKind.SPLICE &&
                            it.id.startsWith("${suture.id}@")
                    }
                ) {
                    failures[method] =
                        OpHookIssue(OpHookIssueCode.ADVICE_MISSING, coordinate.signature)
                }
            }
        }

        val checkedAt = Instant.now()
        val unclassified = native.filterValues { it == null }.keys
        return OpOperation.entries.map { operation ->
            val targets = native.filterValues { it == operation }.keys
            val issues = buildList {
                if (targets.isEmpty()) add(OpHookIssue(OpHookIssueCode.NMS_TARGET_MISSING))
                for (method in unclassified) {
                    add(
                        OpHookIssue(
                            OpHookIssueCode.OPERATION_UNKNOWN,
                            method.coordinate().signature,
                        )
                    )
                    failures[method]?.let(::add)
                }
                (bukkit + targets).mapNotNull(failures::get).forEach(::add)
            }
            OpHookStatus(
                operation,
                bukkit.count { it !in failures },
                bukkit.size,
                targets.count { it !in failures },
                targets.size,
                issues,
                checkedAt,
            )
        }
    }

    /** 和固定版本的 Incision 使用同一个 JVM 选项及自动后端选择顺序。 */
    private fun selectBackend(): Backend? {
        // 分段写属性前缀，保留 Gradle 重定位前的 JVM 启动选项。
        val property = listOf("taboolib", "incision", "backend").joinToString(".")
        val candidates =
            when (System.getProperty(property, "auto").lowercase()) {
                "instrumentation" -> listOf(InstrumentationBackend)
                "jvmti" -> listOf(JvmtiBackend)
                else -> listOf(InstrumentationBackend, JvmtiBackend)
            }
        return candidates.firstOrNull { it.available() }
    }

    /** 在已注册的 weaver 后观察字节码，等 JVM 接受重转换后才采用观测结果。 */
    private fun observe(
        backend: Backend,
        owner: Class<*>,
        methods: List<Method>,
    ): Set<MethodCoordinate>? {
        val bytes = AtomicReference<ByteArray>()
        val token =
            backend.addTransformer(owner.name) { transformed ->
                if (Scalpel.currentTransformLoader.get() === owner.classLoader) {
                    bytes.set(transformed)
                }
                null
            }
        try {
            if (backend === InstrumentationBackend) {
                val instrumentation = InstrumentationBackend.ensure() ?: return null
                instrumentation.retransformClasses(owner)
            } else if (!backend.retransform(owner.name)) {
                return null
            }
        } finally {
            token.remove()
        }

        val snapshot = bytes.get() ?: return null
        val coordinates = methods.mapTo(hashSetOf()) { it.coordinate() }
        val woven = hashSetOf<MethodCoordinate>()
        ClassReader(snapshot)
            .accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        val coordinate =
                            MethodCoordinate(Type.getInternalName(owner), name, descriptor)
                        if (coordinate !in coordinates) return null
                        return object : MethodVisitor(Opcodes.ASM9) {
                            private var spliceKey = false

                            override fun visitLdcInsn(value: Any?) {
                                if (value == "${coordinate.signature}@SPLICE") spliceKey = true
                            }

                            override fun visitMethodInsn(
                                opcode: Int,
                                owner: String,
                                name: String,
                                descriptor: String,
                                isInterface: Boolean,
                            ) {
                                if (
                                    spliceKey &&
                                        opcode == Opcodes.INVOKESTATIC &&
                                        owner == BRIDGE &&
                                        name == "dispatch" &&
                                        descriptor == DISPATCH_DESCRIPTOR
                                ) {
                                    woven += coordinate
                                }
                            }
                        }
                    }
                },
                ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
        return woven
    }

    private fun Method.coordinate(): MethodCoordinate =
        MethodCoordinate(Type.getInternalName(declaringClass), name, Type.getMethodDescriptor(this))
}
