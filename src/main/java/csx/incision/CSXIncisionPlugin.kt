package csx.incision

import csx.incision.interceptor.OpPermissionInterceptor
import taboolib.common.platform.Plugin

/** 在服务端加载插件时安装 OP 拦截，在停用时释放 Incision 句柄。 */
object CSXIncisionPlugin : Plugin() {

    override fun onLoad() {
        OpPermissionInterceptor.install()
    }

    override fun onDisable() {
        OpPermissionInterceptor.uninstall()
    }
}
