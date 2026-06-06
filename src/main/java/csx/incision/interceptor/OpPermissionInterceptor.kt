package csx.incision.interceptor

import csx.incision.core.OpPermissionValidator
import taboolib.module.incision.annotation.Splice
import taboolib.module.incision.annotation.Surgeon
import taboolib.module.incision.annotation.Version
import taboolib.module.incision.api.Theatre

/**
 * OP 权限安全拦截器
 *
 * 本类作为 Taboolib Incision 字节码注入的入口点，负责将拦截请求委托给 OpPermissionValidator 处理。
 * 通过这种设计，实现了拦截逻辑与业务校验逻辑的解耦，符合单一职责原则。
 *
 * <h2>核心职责</h2>
 * <ul>
 *   <li>拦截所有 CraftBukkit 和 NMS 层面的 setOp/addOp/removeOp 方法调用</li>
 *   <li>将拦截事件路由到 OpPermissionValidator 进行双重白名单验证</li>
 *   <li>确保只有授权的调用来源和目标玩家才能执行 OP 权限变更操作</li>
 * </ul>
 *
 * <h2>拦截的方法列表</h2>
 *
 * <h3>Bukkit API 层（10个）</h3>
 * <ul>
 *   <li>CraftPlayer#setOp</li>
 *   <li>CraftOfflinePlayer#setOp</li>
 *   <li>CraftHumanEntity#setOp</li>
 *   <li>CraftBlockCommandSender#setOp</li>
 *   <li>CraftConsoleCommandSender#setOp</li>
 *   <li>CraftEntity#setOp</li>
 *   <li>CraftFunctionCommandSender#setOp</li>
 *   <li>CraftMinecartCommandSender#setOp</li>
 *   <li>CraftRemoteConsoleCommandSender#setOp</li>
 *   <li>ProxiedNativeCommandSender#setOp</li>
 * </ul>
 *
 * <h3>NMS 层（2个）</h3>
 * <ul>
 *   <li>PlayerList#addOp</li>
 *   <li>PlayerList#removeOp</li>
 * </ul>
 *
 * <h3>接口层（1个）</h3>
 * <ul>
 *   <li>ServerOperator#setOp</li>
 * </ul>
 *
 * <h2>技术实现</h2>
 * <ul>
 *   <li>使用 @Surgeon 注解标记为字节码注入类</li>
 *   <li>使用 @Splice 注解定义具体的拦截点</li>
 *   <li>通过 Theatre API 访问方法参数和控制执行流程</li>
 * </ul>
 *
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 * @see csx.incision.core.OpPermissionValidator
 * @see taboolib.module.incision.annotation.Surgeon
 * @see taboolib.module.incision.annotation.Splice
 */
@Surgeon
object OpPermissionInterceptor {

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftPlayerSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftPlayerSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftOfflinePlayer#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftOfflinePlayerSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftOfflinePlayerSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftHumanEntity#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftHumanEntitySetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftHumanEntitySetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftBlockCommandSender#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftBlockCommandSenderSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftBlockCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftConsoleCommandSender#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftConsoleCommandSenderSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftConsoleCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftEntity#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftEntitySetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftEntitySetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftFunctionCommandSender#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftFunctionCommandSenderSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftFunctionCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftMinecartCommandSender#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftMinecartCommandSenderSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftMinecartCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftRemoteConsoleCommandSender#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun craftRemoteConsoleCommandSenderSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "craftRemoteConsoleCommandSenderSetOp")
    }

    @Splice("method:org.bukkit.craftbukkit.v1_12_R1.command.ProxiedNativeCommandSender#setOp(*)void")
    @Version("1.12", "1.12.2")
    fun proxiedNativeCommandSenderSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "proxiedNativeCommandSenderSetOp")
    }

    @Splice("method:net.minecraft.server.v1_12_R1.PlayerList#addOp(*)void")
    @Version("1.12", "1.12.2")
    fun playerListAddOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleGameProfileOp(theatre, "playerListAddOp")
    }

    @Splice("method:net.minecraft.server.v1_12_R1.PlayerList#removeOp(*)void")
    @Version("1.12", "1.12.2")
    fun playerListRemoveOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleGameProfileOp(theatre, "playerListRemoveOp")
    }

    @Splice("method:org.bukkit.permissions.ServerOperator#setOp(*)void")
    @Version("1.8", "26.1.2")
    fun serverOperatorSetOp(theatre: Theatre): Any? {
        return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "serverOperatorSetOp")
    }
}
