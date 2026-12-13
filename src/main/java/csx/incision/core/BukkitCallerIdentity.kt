package csx.incision.core

import java.util.IdentityHashMap
import java.util.function.Function
import java.util.stream.Stream
import org.bukkit.Bukkit

/** 从调用栈中的实际类找到最近的 Bukkit 调用插件。 */
internal object BukkitCallerIdentity {

    private val ownLoader = BukkitCallerIdentity::class.java.classLoader
    private val readFrames: (() -> List<Class<*>>)? by lazy {
        try {
            stackWalkerReader()
        } catch (_: ClassNotFoundException) {
            runCatching { ClassContextReader()::read }.getOrNull()
        } catch (_: ReflectiveOperationException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /** 共享类加载器的归属有歧义时，此调用没有可确认的插件身份。 */
    fun currentPluginName(): String? {
        val reader = readFrames ?: return null
        return runCatching {
                val names = IdentityHashMap<ClassLoader, String?>()
                for (plugin in Bukkit.getPluginManager().plugins) {
                    val loader = plugin.javaClass.classLoader ?: continue
                    names[loader] = if (names.containsKey(loader)) null else plugin.description.name
                }
                // 依次经过拦截器、Bukkit 与 NMS 时，取第一个由插件类加载器定义的调用帧。
                reader()
                    .asSequence()
                    .mapNotNull { it.classLoader }
                    .firstOrNull { it !== ownLoader && names.containsKey(it) }
                    ?.let(names::get)
            }
            .getOrNull()
    }

    /** Java 9 及以上保留实际 Class 引用，通过反射维持 Java 8 的字节码目标。 */
    private fun stackWalkerReader(): () -> List<Class<*>> {
        val walkerType = Class.forName("java.lang.StackWalker")
        val optionType = Class.forName("java.lang.StackWalker\$Option")
        val retain =
            optionType.enumConstants.first { (it as Enum<*>).name == "RETAIN_CLASS_REFERENCE" }
        val walker = walkerType.getMethod("getInstance", optionType).invoke(null, retain)
        val walk = walkerType.getMethod("walk", Function::class.java)
        val declaringClass =
            Class.forName("java.lang.StackWalker\$StackFrame").getMethod("getDeclaringClass")
        val collect =
            Function<Stream<*>, List<Class<*>>> { frames ->
                frames
                    .iterator()
                    .asSequence()
                    .map { declaringClass.invoke(it) as Class<*> }
                    .toList()
            }
        return {
            @Suppress("UNCHECKED_CAST")
            walk.invoke(walker, collect) as List<Class<*>>
        }
    }

    /** Java 8 读取类上下文，实例仅用于获取当前线程的调用类。 */
    @Suppress("DEPRECATION")
    private class ClassContextReader : SecurityManager() {
        fun read(): List<Class<*>> = classContext.asList()
    }
}
