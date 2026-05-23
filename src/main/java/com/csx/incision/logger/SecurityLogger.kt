package com.csx.incision.logger

/**
 * 安全审计日志记录器
 * 
 * 负责记录所有被拦截的 OP 权限操作，提供详细的安全审计信息。
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 */
object SecurityLogger {

    /**
     * 输出拦截日志
     * 
     * 当检测到未授权的 OP 权限设置操作时，输出详细的拦截信息到控制台，
     * 包括方法名、玩家信息和完整的调用栈追踪，用于安全审计和问题排查。
     * 
     * @param methodName 被拦截的方法名称
     * @param playerName 尝试设置 OP 的玩家名称
     * @param playerUuid 尝试设置 OP 的玩家 UUID
     * @param stackTrace 完整的调用栈信息，用于追溯调用来源
     */
    fun logIntercept(
        methodName: String,
        playerName: String,
        playerUuid: String,
        stackTrace: Array<StackTraceElement>
    ) {
        println("[安全拦截] $methodName: 玩家名[$playerName] 玩家UUID[$playerUuid]")
        println("[调用栈追踪]")
        for (element in stackTrace) {
            println("    at $element")
        }
    }
}
