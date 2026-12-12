package csx.incision.core

import csx.incision.config.ConfigUtils
import java.util.UUID
import taboolib.module.incision.api.Theatre

/** Bukkit 和 NMS 路径共用的目标玩家身份。 */
internal data class OpPlayer(val uuid: UUID, val name: String?)

/** 对授予和撤销 OP 使用同一套来源及目标白名单。 */
internal object OpPermissionValidator {

    /** 来源或 UUID 任一白名单命中即可放行。只在来源未命中时解析目标身份。 许可分支把空结果交回 Incision 入口，使原始 void 方法体只执行一次。 */
    fun intercept(theatre: Theatre, player: () -> OpPlayer?): Any? {
        val stack = Thread.currentThread().stackTrace
        val trustedSource =
            ConfigUtils.config.getStringList("settings.filter").any { source ->
                source.isNotBlank() &&
                    stack.any { frame -> frame.className.contains(source, ignoreCase = true) }
            }
        if (trustedSource) {
            return theatre.resume.proceedResult(null)
        }

        val target = player()
        val allowedPlayers = ConfigUtils.config.getStringList("settings.opUniqueId")
        if (target != null && target.uuid.toString() in allowedPlayers) {
            return theatre.resume.proceedResult(null)
        }

        val method = theatre.target
        val name = target?.name ?: "未知"
        val uuid = target?.uuid ?: "未知"
        println("[安全拦截] ${method.ownerClassName}#${method.name}: 玩家名[$name] 玩家UUID[$uuid]")
        println("[调用栈追踪]")
        for (frame in stack) {
            println("    at $frame")
        }

        // Incision 的 void 入口收到非空分派结果时提前返回。
        return theatre.override(Unit)
    }
}
