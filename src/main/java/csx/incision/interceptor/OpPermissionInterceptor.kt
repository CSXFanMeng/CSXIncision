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

    @Volatile private var status: List<OpHookStatus> = uncheckedStatus()

    /** 先注册 Bukkit 与 NMS 切点，再检查授予和撤销的实际织入。 */
    fun install() {
        // 已持有切点时保留原分派和检查时间，避免重复插入。
        if (installed != null) return
        loadIncisionAsm()
        val targets = OpTargets.discover(Bukkit.getServer().javaClass)
        val suture =
            Scalpel.transient {
                for (method in targets.bukkit) {
                    splice(method.incisionDescriptor()) { theatre ->
                        OpPermissionValidator.intercept(theatre) {
                            (theatre.self as? OfflinePlayer)?.let { OpPlayer(it.uniqueId, it.name) }
                        }
                    }
                }
                for ((method, target) in targets.native) {
                    splice(method.incisionDescriptor()) { theatre ->
                        OpPermissionValidator.intercept(theatre) {
                            target.readPlayer(theatre.args.firstOrNull())
                        }
                    }
                }
            }
        installed = suture
        val checked =
            OpHookCheck.inspect(
                targets.bukkit,
                targets.native.mapValues { it.value.operation },
                suture,
            )
        status = checked
        for (operation in checked) {
            for (line in operation.lines()) {
                if (operation.state == OpHookState.ACTIVE) info(line) else warning(line)
            }
        }
    }

    /** 命令只读取一次已发布的快照，避免两项状态来自不同轮检查。 */
    fun statusLines(): List<String> = status.flatMap(OpHookStatus::lines)

    private fun uncheckedStatus(): List<OpHookStatus> =
        OpOperation.entries.map { OpHookStatus(it, 0, 0, 0, 0, emptyList(), null) }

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
            return
        }
        installed = null
        status = uncheckedStatus()
        info("OP 拦截点已恢复")
    }

    /** 使用实际声明类和精确参数类型，区分同名重载与继承方法。 */
    private fun Method.incisionDescriptor(): String {
        val parameters = parameterTypes.joinToString(",") { it.typeName }
        return "${declaringClass.name}#$name($parameters)void"
    }
}
