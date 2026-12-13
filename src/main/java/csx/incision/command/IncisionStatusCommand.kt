package csx.incision.command

import csx.incision.interceptor.OpPermissionInterceptor
import taboolib.common.platform.ProxyCommandSender
import taboolib.common.platform.command.CommandBody
import taboolib.common.platform.command.CommandHeader
import taboolib.common.platform.command.PermissionDefault
import taboolib.common.platform.command.subCommandExec

/** 向控制台和拥有独立状态权限的管理员提供最近一次切点检查结果。 */
@CommandHeader(
    name = "csxincision",
    description = "查看 CSXIncision 的切点状态",
    usage = "/csxincision status",
    permission = "csxincision.status",
    permissionDefault = PermissionDefault.OP,
)
internal object IncisionStatusCommand {

    @CommandBody
    val status =
        subCommandExec<ProxyCommandSender> {
            OpPermissionInterceptor.statusLines().forEach(sender::sendMessage)
        }
}
