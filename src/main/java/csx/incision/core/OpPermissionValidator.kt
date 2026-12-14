package csx.incision.core

import csx.incision.config.ConfigUtils
import java.util.UUID
import taboolib.common.platform.function.info
import taboolib.module.incision.api.Theatre

/** Bukkit 和 NMS 路径共用的目标玩家身份。 */
internal data class OpPlayer(val uuid: UUID, val name: String?)

/** 对授予和撤销 OP 使用同一套来源及目标白名单。 */
internal object OpPermissionValidator {

    /** 来源或 UUID 任一白名单命中即可放行。空分派结果使 void 方法在其宿主类内继续执行。 这个入口也适用于重载切点，许可分支无需调用 Incision 提取的伴生方法体。 */
    fun intercept(theatre: Theatre, player: () -> OpPlayer?): Any? {
        val config = ConfigUtils.config
        val mode =
            (config.getString("settings.sourceMatchMode", "legacy") ?: "legacy").trim().lowercase()
        val stack = if (mode == "legacy") Thread.currentThread().stackTrace else null
        val rules = config.getStringList("settings.filter")
        val pluginName =
            if (mode == "plugin" && rules.any(String::isNotBlank))
                BukkitCallerIdentity.currentPluginName()
            else null
        for ((index, rule) in rules.withIndex()) {
            if (rule.isBlank()) continue
            val matchedSource =
                when (mode) {
                    "legacy" ->
                        stack
                            ?.firstOrNull { it.className.contains(rule, ignoreCase = true) }
                            ?.className
                    "plugin" -> pluginName?.takeIf { it == rule }
                    else -> null
                }
            if (matchedSource != null) {
                info(
                    "OP_SOURCE_MATCH mode=$mode ruleIndex=${index + 1} " +
                        "rule=${rule.auditValue()} source=${matchedSource.auditValue()} " +
                        "target=${theatre.target.signature}"
                )
                return theatre.resume.proceedResult(null)
            }
        }

        // 来源缺失、未命中或不可确认时，继续核对目标 UUID。
        val target = player()
        val allowedPlayers = config.getStringList("settings.opUniqueId")
        if (target != null && target.uuid.toString() in allowedPlayers) {
            return theatre.resume.proceedResult(null)
        }

        val method = theatre.target
        val name = target?.name ?: "未知"
        val uuid = target?.uuid ?: "未知"
        println("[安全拦截] ${method.ownerClassName}#${method.name}: 玩家名[$name] 玩家UUID[$uuid]")
        println("[调用栈追踪]")
        for (frame in stack ?: Thread.currentThread().stackTrace) {
            println("    at $frame")
        }

        // Incision 的 void 入口收到非空分派结果时提前返回。
        return theatre.override(Unit)
    }

    /** 单条审计记录占一行，规则和来源保留可读的引号边界。 */
    private fun String.auditValue(): String =
        "\"" +
            replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t") +
            "\""
}
