package csx.incision.interceptor

import csx.incision.core.OpPermissionValidator
import csx.incision.core.OpPlayer
import java.lang.reflect.Method
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.objectweb.asm.Type
import taboolib.common.env.JarRelocation
import taboolib.common.env.RuntimeEnv
import taboolib.common.platform.function.info
import taboolib.common.platform.function.warning
import taboolib.module.incision.annotation.SurgeryDesk
import taboolib.module.incision.api.Suture
import taboolib.module.incision.dsl.Scalpel

/** 把当前核心的具体 OP 方法绑定到校验器，并持有运行时撤销句柄。 */
@SurgeryDesk
internal object OpPermissionInterceptor {

    private var installed: Suture? = null

    /** 先准备共享织入依赖，再用一组切点注册 Bukkit 和 NMS 路径。 */
    fun install() {
        check(installed == null) { "OP interception is already installed" }
        loadIncisionAsm()
        val targets = OpTargets.discover(Bukkit.getServer().javaClass)
        installed =
            Scalpel.transient {
                for (method in targets.bukkit) {
                    splice(method.incisionDescriptor()) { theatre ->
                        OpPermissionValidator.intercept(theatre) {
                            (theatre.self as? OfflinePlayer)?.let { OpPlayer(it.uniqueId, it.name) }
                        }
                    }
                }
                for ((method, readPlayer) in targets.native) {
                    splice(method.incisionDescriptor()) { theatre ->
                        OpPermissionValidator.intercept(theatre) {
                            readPlayer(theatre.args.firstOrNull())
                        }
                    }
                }
            }
        info("已注册 OP 拦截点：Bukkit ${targets.bukkit.size}，NMS ${targets.native.size}")
    }

    /** ASM 的树模型和帧校验与 Incision 共享同一类加载器。 */
    private fun loadIncisionAsm() {
        // 按已加载的 Type 取得目标包名，原始包名保持为 Maven 构件使用的命名空间。
        val asmSource = listOf("org", "objectweb", "asm").joinToString(".") + "."
        val asmRuntime = Type::class.java.`package`.name + "."
        val relocation = listOf(JarRelocation(asmSource, asmRuntime))
        for (artifact in listOf("asm-tree", "asm-analysis", "asm-util")) {
            RuntimeEnv.ENV_DEPENDENCY.loadDependency(
                "org.ow2.asm:$artifact:9.8",
                false,
                relocation,
                attachToSharedCore = true,
            )
        }
    }

    /** 恢复原方法并释放分派注册。共享运行时可能已先清理同一切点。 */
    fun uninstall() {
        val suture = installed ?: return
        if (suture.state != Suture.State.HEALED && !suture.heal()) {
            warning("OP 拦截点恢复失败，请检查 Incision 日志")
        }
        installed = null
    }

    /** 使用实际声明类和精确参数类型，区分同名重载与继承方法。 */
    private fun Method.incisionDescriptor(): String {
        val parameters = parameterTypes.joinToString(",") { it.typeName }
        return "${declaringClass.name}#$name($parameters)void"
    }
}
