package com.csx.incision.handler

import com.csx.incision.logger.SecurityLogger
import org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer
import taboolib.module.incision.annotation.Splice
import taboolib.module.incision.annotation.Surgeon
import taboolib.module.incision.api.Theatre

/**
 * Bukkit API 层 OP 权限拦截器
 * 
 * 拦截所有 CraftBukkit 实体类和 CommandSender 实现类的 setOp 方法调用。
 * 包括：CraftPlayer、CraftOfflinePlayer、CraftHumanEntity 等 10 个类。
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 */
@Surgeon
object BukkitOpHandler {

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
    private fun handleCraftPlayerSetOp(theatre: Theatre, methodName: String): Any? {
        val args = theatre.arg<Boolean>(0)
        val stackTrace = Thread.currentThread().stackTrace

        // 第一层：检查调用来源白名单
        if (OpValidator.isInFilterWhitelist(stackTrace)) {
            return theatre.resume.proceed()
        }

        // 第二层：检查玩家 UUID 白名单
        val player: CraftPlayer? = theatre.selfAs<CraftPlayer>()
        if (player != null) {
            if (!OpValidator.isInOpWhitelist(player.uniqueId.toString())) {
                SecurityLogger.logIntercept(
                    "$methodName(参数:$args)",
                    player.name,
                    player.uniqueId.toString(),
                    stackTrace
                )
                return theatre.override(player)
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

    @Splice("method:org.bukkit.permissions.ServerOperator#setOp(*)void")
    fun serverOperatorSetOp(theatre: Theatre): Any? {
        return handleCraftPlayerSetOp(theatre, "serverOperatorSetOp")
    }
}
