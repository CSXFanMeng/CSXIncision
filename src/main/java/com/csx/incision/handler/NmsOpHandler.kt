package com.csx.incision.handler

import com.csx.incision.logger.SecurityLogger
import com.mojang.authlib.GameProfile
import taboolib.module.incision.annotation.Splice
import taboolib.module.incision.annotation.Surgeon
import taboolib.module.incision.api.Theatre

/**
 * NMS 层 OP 权限拦截器
 * 
 * 拦截 Minecraft 服务端底层 PlayerList 的 addOp 和 removeOp 方法调用。
 * 这是最底层的权限管理接口，防止绕过 Bukkit API 的直接调用。
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 */
@Surgeon
object NmsOpHandler {

    /**
     * 验证并处理 GameProfile 类型的 addOp/removeOp 操作
     * 
     * 这是针对 NMS（Net Minecraft Server）层面 PlayerList 类的专用验证处理器。
     * 与 Bukkit API 层处理器不同，这里处理的是 GameProfile 对象而非 CraftPlayer。
     * 
     * @param theatre Incision 拦截上下文，提供方法参数访问和执行控制
     * @param methodName 当前拦截的方法名称（playerListAddOp 或 playerListRemoveOp）
     * @return 继续执行原方法或被拦截后的返回值
     */
    private fun handleGameProfileOp(theatre: Theatre, methodName: String): Any? {
        val stackTrace = Thread.currentThread().stackTrace

        // 第一层：检查调用来源白名单
        if (OpValidator.isInFilterWhitelist(stackTrace)) {
            return theatre.resume.proceed()
        }

        // 第二层：检查 GameProfile UUID 白名单
        val gameProfile: GameProfile? = theatre.arg<GameProfile>(0)
        if (gameProfile != null) {
            if (!OpValidator.isInOpWhitelist(gameProfile.id.toString())) {
                SecurityLogger.logIntercept(
                    methodName,
                    gameProfile.name,
                    gameProfile.id.toString(),
                    stackTrace
                )
                return theatre.override(gameProfile)
            }
        }

        return theatre.resume.proceed()
    }

    @Splice("method:net.minecraft.server.v1_12_R1.PlayerList#addOp(*)void")
    fun playerListAddOp(theatre: Theatre): Any? {
        return handleGameProfileOp(theatre, "playerListAddOp")
    }

    @Splice("method:net.minecraft.server.v1_12_R1.PlayerList#removeOp(*)void")
    fun playerListRemoveOp(theatre: Theatre): Any? {
        return handleGameProfileOp(theatre, "playerListRemoveOp")
    }
}
