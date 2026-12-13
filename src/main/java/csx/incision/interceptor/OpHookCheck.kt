package csx.incision.interceptor

import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicReference
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning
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
    fun report(targets: OpTargets, suture: Suture) {
        val backend = selectBackend()
        val failures = hashMapOf<Method, String>()
        for ((owner, methods) in
            (targets.bukkit + targets.native.keys).groupBy { it.declaringClass }) {
            if (backend == null) {
                methods.forEach { failures[it] = "织入后端不可用" }
                continue
            }
            val result = runCatching { observe(backend, owner, methods) }
            val observation = result.getOrNull()
            if (observation == null) {
                val reason =
                    result.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }
                        ?: "重转换未能提供字节码"
                methods.forEach { failures[it] = "未确认（$reason）" }
                continue
            }
            for (method in methods) {
                val coordinate = method.coordinate()
                val advice = TheatreDispatcher.findChain(coordinate)?.list().orEmpty()
                if (coordinate !in observation) {
                    failures[method] = "未发现 SPLICE 入口"
                } else if (
                    advice.none {
                        it.enabled &&
                            it.kind == AdviceKind.SPLICE &&
                            it.id.startsWith("${suture.id}@")
                    }
                ) {
                    failures[method] = "未发现本插件的分派条目"
                }
            }
        }

        val unclassified = targets.native.filterValues { it.operation == null }.keys
        for (operation in OpOperation.entries) {
            val native = targets.native.filterValues { it.operation == operation }.keys
            val missing = (targets.bukkit + native).filter { it in failures }
            val counts =
                "Bukkit ${targets.bukkit.count { it !in failures }}/${targets.bukkit.size}，" +
                    "NMS ${native.count { it !in failures }}/${native.size}"
            val label = "OP ${operation.label}切点"
            if (native.isNotEmpty() && unclassified.isEmpty() && missing.isEmpty()) {
                info("$label 已生效（$counts）")
                continue
            }
            val details = buildList {
                if (native.isEmpty()) add("未定位到对应的 NMS 方法")
                if (unclassified.isNotEmpty()) {
                    add("操作归属未确认: ${unclassified.joinToString { it.coordinate().signature }}")
                }
                for (method in missing) {
                    add("${method.coordinate().signature} ${failures.getValue(method)}")
                }
            }
            warning("$label 未完整确认生效（$counts）${details.joinToString("；", prefix = " ")}")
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
