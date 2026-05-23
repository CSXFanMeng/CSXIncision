package com.csx.incision.config

import taboolib.module.configuration.Config
import taboolib.module.configuration.Configuration

/**
 * 配置管理器
 * 
 * 管理插件的所有配置项，支持自动热重载。
 * 
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 */
object ConfigManager {
    
    /**
     * 主配置文件
     * 
     * 使用 TabooLib 的 @Config 注解，支持自动加载和热重载。
     * 配置文件路径：plugins/CSXIncision/config.yml
     */
    @Config(autoReload = true)
    lateinit var config: Configuration
}
