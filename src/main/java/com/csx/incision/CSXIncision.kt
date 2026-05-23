package com.csx.incision

import taboolib.common.platform.Plugin

/**
 * CSXIncision 主插件入口
 * 
 * 基于 TabooLib 6.3.0 框架开发的 Minecraft OP 权限安全管理插件。
 * 利用 Incision 字节码注入技术，实现双重白名单验证机制。
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 */
class CSXIncision : Plugin() {

    override fun onEnable() {
        // Incision 在 CONST 阶段已完成织入，无需额外初始化
    }

    override fun onDisable() {
        // 无需清理资源
    }
}
