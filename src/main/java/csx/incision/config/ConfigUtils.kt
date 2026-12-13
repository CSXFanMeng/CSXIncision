package csx.incision.config

import taboolib.module.configuration.Config
import taboolib.module.configuration.Configuration

/**
 * 配置管理工具类
 *
 * 负责加载和管理插件配置文件，支持自动热重载。 使用 TabooLib 的 @Config 注解实现配置的自动化管理。
 *
 * <h2>配置项说明</h2>
 * <ul>
 * <li><b>settings.sourceMatchMode</b> - 调用来源匹配模式，默认沿用类名关键字</li>
 * <li><b>settings.filter</b> - 调用来源白名单，按配置模式解释规则</li>
 * <li><b>settings.opUniqueId</b> - 允许设置 OP 的玩家 UUID 列表，用于第二层验证</li>
 * </ul>
 *
 * <h2>配置特性</h2>
 * <ul>
 * <li>自动热重载：修改配置文件后无需重启服务器</li>
 * <li>类型安全：通过 Configuration API 进行类型安全的配置访问</li>
 * <li>默认值支持：配置缺失时使用安全的默认值</li>
 * </ul>
 *
 * <h2>使用示例</h2>
 * <pre>{@code
 * // 访问配置
 * val filterList = ConfigUtils.config.getList("settings.filter")
 * val opUuids = ConfigUtils.config.getList("settings.opUniqueId")
 * }</pre>
 *
 * @see taboolib.module.configuration.Config
 * @see taboolib.module.configuration.Configuration
 * @author CSXFan_Meng
 * @since 1.0.0
 * @version 1.0.0
 */
object ConfigUtils {
    @Config(autoReload = true) lateinit var config: Configuration
}
