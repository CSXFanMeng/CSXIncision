package com.csx.incision.handler

import com.csx.incision.config.ConfigManager

/**
 * OP 权限验证器
 * 
 * 实现双重白名单验证机制：
 * 1. 调用来源白名单验证（宽松匹配）
 * 2. 玩家 UUID 白名单验证（精确匹配）
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 */
object OpValidator {

    /**
     * 检查调用来源是否在白名单中
     * 
     * 遍历当前线程的调用栈，检查是否有类名包含配置中 settings.filter 指定的关键字。
     * 这是一种宽松匹配策略，只要类名中包含关键字即认为可信。
     * 
     * @param stackTrace 当前线程的调用栈数组
     * @return true 如果调用来源在白名单中，false 否则
     * @see ConfigManager.config
     */
    fun isInFilterWhitelist(stackTrace: Array<StackTraceElement>): Boolean {
        return ConfigManager.config.getList("settings.filter")?.stream()
            ?.anyMatch { filter ->
                stackTrace.any { it.className.contains(filter.toString(), ignoreCase = true) }
            } ?: false
    }

    /**
     * 检查玩家 UUID 是否在白名单中
     * 
     * 精确匹配玩家的 UUID 字符串与配置中 settings.opUniqueId 列表中的值。
     * 只有完全匹配的 UUID 才被允许设置 OP 权限。
     * 
     * @param playerUuid 玩家的 UUID 字符串表示
     * @return true 如果玩家 UUID 在白名单中，false 否则
     * @see ConfigManager.config
     */
    fun isInOpWhitelist(playerUuid: String): Boolean {
        return ConfigManager.config.getList("settings.opUniqueId")?.stream()
            ?.anyMatch { opUniqueId -> playerUuid == opUniqueId } ?: false
    }
}
