package enable.csx.incision

import com.mojang.authlib.GameProfile
import org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer
import taboolib.module.incision.annotation.Splice
import taboolib.module.incision.annotation.Surgeon
import taboolib.module.incision.api.Theatre

/**
 * OP 权限安全拦截器
 * 
 * 本类使用 Taboolib Incision 字节码注入技术，对 Minecraft 服务器中所有涉及 OP 权限设置的方法进行拦截和验证。
 * 通过双重白名单机制（调用来源白名单 + 玩家 UUID 白名单）防止未授权的权限提升操作。
 * 
 * ## 核心功能
 * - 拦截所有 CraftBukkit 和 NMS 层面的 setOp/addOp/removeOp 方法调用
 * - 验证调用来源是否在 settings.filter 白名单中
 * - 验证目标玩家 UUID 是否在 settings.opUniqueId 白名单中
 * - 记录所有被拦截的操作及其完整调用栈
 * 
 * ## 安全策略
 * 1. **第一层验证**：检查调用栈中是否包含白名单中的类名关键字（settings.filter）
 *    - 如果匹配，直接放行（信任的插件或系统调用）
 * 2. **第二层验证**：检查目标玩家的 UUID 是否在白名单中（settings.opUniqueId）
 *    - 如果匹配，允许设置 OP 权限
 *    - 如果不匹配，拦截操作并输出详细日志
 * 
 * ## 拦截的方法
 * - CraftPlayer、CraftOfflinePlayer、CraftHumanEntity 等 10 个 Bukkit 实体类的 setOp 方法
 * - PlayerList 的 addOp 和 removeOp 方法（NMS 层面）
 * - ServerOperator 接口的 setOp 方法
 * 
 * ## 配置说明
 * 参见 config.yml：
 * ```yaml
 * settings:
 *   filter:           # 调用来源白名单（类名关键字）
 *     - ""
 *   opUniqueId:       # 允许设置 OP 的玩家 UUID 列表
 *     - ""
 * ```
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 * @see ConfigUtils
 */
@Surgeon
object IncisionTest {
    
    /**
     * 检查调用来源是否在白名单中
     * 
     * 遍历当前线程的调用栈，检查是否有类名包含配置中 settings.filter 指定的关键字。
     * 这是一种宽松匹配策略，只要类名中包含关键字即认为可信。
     * 
     * @param stackTrace 当前线程的调用栈数组
     * @return true 如果调用来源在白名单中，false 否则
     * @see ConfigUtils.config
     */
    private fun isInFilterWhitelist(stackTrace: Array<StackTraceElement>): Boolean {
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
     * @see ConfigUtils.config
     */
    private fun isInOpWhitelist(playerUuid: String): Boolean {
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
    private fun logIntercept(methodName: String, playerName: String, playerUuid: String, stackTrace: Array<StackTraceElement>) {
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
     * 验证流程：
     * 1. 获取 setOp 方法的布尔参数（true=设为OP，false=取消OP）
     * 2. 获取当前线程调用栈
     * 3. 检查调用来源白名单（settings.filter）- 通过则直接放行
     * 4. 提取 CraftPlayer 对象并检查其 UUID 白名单（settings.opUniqueId）
     * 5. 如果未通过验证，拦截操作并输出日志
     * 
     * @param theatre Incision 拦截上下文，提供方法参数访问和执行控制
     * @param methodName 当前拦截的方法名称，用于日志输出
     * @return 继续执行原方法或被拦截后的返回值
     * @see Theatre
     * @see CraftPlayer
     */
    private fun handleCraftPlayerSetOp(theatre: Theatre, methodName: String): Any? {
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
     * 验证流程：
     * 1. 获取当前线程调用栈
     * 2. 检查调用来源白名单（settings.filter）- 通过则直接放行
     * 3. 提取 GameProfile 参数并检查其 UUID 白名单（settings.opUniqueId）
     * 4. 如果未通过验证，拦截操作并输出日志
     * 
     * 适用场景：
     * - net.minecraft.server.v1_12_R1.PlayerList#addOp(GameProfile)
     * - net.minecraft.server.v1_12_R1.PlayerList#removeOp(GameProfile)
     * 
     * @param theatre Incision 拦截上下文，提供方法参数访问和执行控制
     * @param methodName 当前拦截的方法名称（playerListAddOp 或 playerListRemoveOp）
     * @return 继续执行原方法或被拦截后的返回值
     * @see Theatre
     * @see GameProfile
     */
    private fun handleGameProfileOp(theatre: Theatre, methodName: String): Any? {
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
    
    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer#setOp(*)void")
    fun craftPlayerSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftPlayerSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftOfflinePlayer#setOp(*)void")
    fun craftOfflinePlayerSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftOfflinePlayerSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftHumanEntity#setOp(*)void")
    fun craftHumanEntitySetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftHumanEntitySetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftBlockCommandSender#setOp(*)void")
    fun craftBlockCommandSenderSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftBlockCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftConsoleCommandSender#setOp(*)void")
    fun craftConsoleCommandSenderSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftConsoleCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftEntity#setOp(*)void")
    fun craftEntitySetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftEntitySetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftFunctionCommandSender#setOp(*)void")
    fun craftFunctionCommandSenderSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftFunctionCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftMinecartCommandSender#setOp(*)void")
    fun craftMinecartCommandSenderSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftMinecartCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftRemoteConsoleCommandSender#setOp(*)void")
    fun craftRemoteConsoleCommandSenderSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "craftRemoteConsoleCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.command.ProxiedNativeCommandSender#setOp(*)void")
    fun proxiedNativeCommandSenderSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "proxiedNativeCommandSenderSetOp")
    }

    @Splice("method:net.minecraft.server.v1_12_R1.PlayerList#addOp(*)void")
    fun playerListAddOp(theatre: Theatre): Any? {
        return handleGameProfileOp(theatre, "playerListAddOp")
    }

    @Splice("method:net.minecraft.server.v1_12_R1.PlayerList#removeOp(*)void")
    fun playerListRemoveOp(theatre: Theatre): Any? {
        return handleGameProfileOp(theatre, "playerListRemoveOp")
    }

    @Splice("method:org.bukkit.permissions.ServerOperator#setOp(*)void")
    fun serverOperatorSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "serverOperatorSetOp")
    }
}