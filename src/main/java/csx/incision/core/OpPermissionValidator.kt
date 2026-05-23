package csx.incision.core

import com.mojang.authlib.GameProfile
import csx.incision.config.ConfigUtils
import org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer
import taboolib.module.incision.api.Theatre

/**
 * OP 权限校验器
 *
 * 核心业务逻辑层，负责执行双重白名单验证策略。
 * 本类实现了插件的核心安全机制，确保只有授权的调用来源和目标玩家才能执行 OP 权限变更操作。
 *
 * <h2>验证流程</h2>
 * <ol>
 *   <li><b>第一层验证</b>：检查调用来源是否在白名单中（settings.filter）
 *     <ul>
 *       <li>遍历调用栈，匹配类名关键字</li>
 *       <li>通过则直接放行（信任的插件或系统调用）</li>
 *     </ul>
 *   </li>
 *   <li><b>第二层验证</b>：检查目标玩家 UUID 是否在白名单中（settings.opUniqueId）
 *     <ul>
 *       <li>精确匹配 UUID 字符串</li>
 *       <li>通过则允许操作，否则拦截并记录日志</li>
 *     </ul>
 *   </li>
 * </ol>
 *
 * <h2>设计原则</h2>
 * <ul>
 *   <li><b>单一职责</b>：仅负责权限校验逻辑，不包含字节码注入相关代码</li>
 *   <li><b>高内聚</b>：所有校验相关的方法集中在此类</li>
 *   <li><b>低耦合</b>：通过 ConfigUtils 访问配置，不依赖具体实现</li>
 *   <li><b>可测试性</b>：纯业务逻辑，易于编写单元测试</li>
 * </ul>
 *
 * <h2>安全策略</h2>
 * <ul>
 *   <li>双重验证机制：调用来源 + 目标玩家 UUID</li>
 *   <li>详细日志记录：拦截时输出完整调用栈，便于安全审计</li>
 *   <li>最小权限原则：仅允许白名单中的玩家获得 OP 权限</li>
 * </ul>
 *
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 * @see csx.incision.config.ConfigUtils
 * @see csx.incision.interceptor.OpPermissionInterceptor
 */
object OpPermissionValidator {

    /**
     * 检查调用来源是否在白名单中
     *
     * 遍历当前线程的调用栈，检查是否有类名包含配置中 settings.filter 指定的关键字。
     * 这是一种宽松匹配策略，只要类名中包含关键字即认为可信。
     *
     * @param stackTrace 当前线程的调用栈数组
     * @return true 如果调用来源在白名单中，false 否则
     */
    fun isInFilterWhitelist(stackTrace: Array<StackTraceElement>): Boolean {
        return ConfigUtils.config.getList("settings.filter")?.stream()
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
     */
    fun isInOpWhitelist(playerUuid: String): Boolean {
        return ConfigUtils.config.getList("settings.opUniqueId")?.stream()
            ?.anyMatch { opUniqueId -> playerUuid == opUniqueId } ?: false
    }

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
    fun logIntercept(methodName: String, playerName: String, playerUuid: String, stackTrace: Array<StackTraceElement>) {
        println("[安全拦截] $methodName: 玩家名[$playerName] 玩家UUID[$playerUuid]")
        println("[调用栈追踪]")
        for (element in stackTrace) {
            println("    at $element")
        }
    }

    /**
     * 验证并处理 CraftPlayer 类型的 setOp 操作
     *
     * 这是针对 Bukkit API 层面各种 CommandSender 和 Entity 类的通用验证处理器。
     * 执行双重白名单验证流程，确保只有授权的调用才能设置 OP 权限。
     *
     * @param theatre Incision 拦截上下文，提供方法参数访问和执行控制
     * @param methodName 当前拦截的方法名称，用于日志输出
     * @return 继续执行原方法或被拦截后的返回值
     */
    fun handleCraftPlayerSetOp(theatre: Theatre, methodName: String): Any? {
        val args = theatre.arg<Boolean>(0)
        val stackTrace = Thread.currentThread().stackTrace

        // 第一层：检查调用来源白名单
        if (isInFilterWhitelist(stackTrace)) {
            return theatre.resume.proceed()
        }

        // 第二层：检查玩家 UUID 白名单
        val player: CraftPlayer? = theatre.selfAs<CraftPlayer>()
        if (player != null) {
            if (!isInOpWhitelist(player.uniqueId.toString())) {
                logIntercept("$methodName(参数:$args)", player.name, player.uniqueId.toString(), stackTrace)
                return theatre.override(player)
            }
        }

        return theatre.resume.proceed()
    }

    /**
     * 验证并处理 GameProfile 类型的 addOp/removeOp 操作
     *
     * 这是针对 NMS（Net Minecraft Server）层面 PlayerList 类的专用验证处理器。
     * 与 CraftPlayer 处理器不同，这里处理的是 GameProfile 对象而非 CraftPlayer。
     *
     * @param theatre Incision 拦截上下文，提供方法参数访问和执行控制
     * @param methodName 当前拦截的方法名称（playerListAddOp 或 playerListRemoveOp）
     * @return 继续执行原方法或被拦截后的返回值
     */
    fun handleGameProfileOp(theatre: Theatre, methodName: String): Any? {
        val stackTrace = Thread.currentThread().stackTrace

        // 第一层：检查调用来源白名单
        if (isInFilterWhitelist(stackTrace)) {
            return theatre.resume.proceed()
        }

        // 第二层：检查 GameProfile UUID 白名单
        val gameProfile: GameProfile? = theatre.arg<GameProfile>(0)
        if (gameProfile != null) {
            if (!isInOpWhitelist(gameProfile.id.toString())) {
                logIntercept(methodName, gameProfile.name, gameProfile.id.toString(), stackTrace)
                return theatre.override(gameProfile)
            }
        }

        return theatre.resume.proceed()
    }
}
