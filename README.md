# CSXIncision

<div align="center">

[![Version](https://img.shields.io/badge/version-1.0.0-blue.svg)](gradle.properties)
[![Kotlin](https://img.shields.io/badge/kotlin-1.9.25-purple.svg)](build.gradle.kts)
[![TabooLib](https://img.shields.io/badge/taboolib-6.3.0-green.svg)](build.gradle.kts)
[![Minecraft](https://img.shields.io/badge/minecraft-1.12.2-brightgreen.svg)](build.gradle.kts)
[![License](https://img.shields.io/badge/license-MIT-orange.svg)](LICENSE)

**基于 TabooLib Incision 字节码注入技术的 Minecraft OP 权限安全拦截插件**

[功能特性](#-功能特性) • [快速开始](#-快速开始) • [配置指南](#-配置指南) • [架构设计](#-架构设计) • [开发指南](#-开发指南)

</div>

---

## 📋 项目概述

CSXIncision 是一款专为 Minecraft 1.12.2 服务器设计的 OP 权限安全管理插件。本插件利用 **TabooLib Incision 字节码注入技术**
，在 JVM 层面拦截所有涉及 OP 权限设置的方法调用，通过**双重白名单验证机制**防止未授权的权限提升操作，为服务器提供企业级的安全防护。

### 🎯 核心功能

- ✅ **字节码级别拦截**：在 CraftBukkit 和 NMS 层面拦截 13 个 OP 权限相关方法
- ✅ **双重白名单验证**：调用来源白名单 + 玩家 UUID 白名单
- ✅ **自动热重载**：修改配置文件后无需重启服务器
- ✅ **详细审计日志**：记录所有被拦截的操作及完整调用栈
- ✅ **高性能设计**：可信来源直接放行，减少不必要的验证开销

### 🛡️ 安全策略

```
第一层验证：检查调用来源是否在白名单中（settings.filter）
  ↓ 通过 → 直接放行（信任的插件或系统调用）
  ↓ 未通过 → 进入第二层验证

第二层验证：检查目标玩家 UUID 是否在白名单中（settings.opUniqueId）
  ↓ 通过 → 允许设置 OP 权限
  ↓ 未通过 → 拦截操作并输出详细日志
```

---

## ✨ 功能特性

| 特性       | 说明                            |
|----------|-------------------------------|
| **全面拦截** | 覆盖 Bukkit API、NMS、接口层共 13 个方法 |
| **灵活匹配** | 支持宽松匹配（类名关键字）和精确匹配（UUID）      |
| **性能优化** | 可信来源跳过二次验证，降低性能开销             |
| **安全审计** | 拦截时输出完整调用栈，便于问题追溯             |
| **热重载**  | 配置修改即时生效，无需重启服务器              |
| **最小权限** | 遵循最小权限原则，仅允许白名单玩家获得 OP        |

---

## 🚀 快速开始

### 环境要求

- **JDK**: 8 或更高版本
- **Gradle**: 7.0 或更高版本
- **Minecraft**: 1.12.2 (CraftBukkit/Spigot/Paper)
- **TabooLib**: 6.3.0（已内置）

### 编译项目

```bash
# 克隆仓库
git clone https://github.com/your-repo/CSXIncision.git
cd CSXIncision

# 编译项目（Windows）
gradlew.bat clean build

# 编译项目（Linux/Mac）
./gradlew clean build
```

编译完成后，生成的插件文件位于：`build/libs/CSXIncision-1.0.0.jar`

### 安装部署

1. **复制插件文件**
   ```bash
   cp build/libs/CSXIncision-1.0.0.jar <服务器目录>/plugins/
   ```

2. **启动服务器**
   ```bash
   # 首次启动会自动生成配置文件
   java -jar server.jar
   ```

3. **配置白名单**

   编辑 `plugins/CSXIncision/config.yml`，添加可信插件和管理员 UUID：
   ```yaml
   settings:
     filter:
       - "LuckPerms"
       - "Essentials"
     opUniqueId:
       - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"  # 服主 UUID
   ```

4. **重载配置**
   ```bash
   # 修改配置后无需重启，插件会自动热重载
   # 或者手动重载
   /tabooLib reload
   ```

---

## 📖 配置指南

### 配置文件结构

```yaml
# ============================================================================
# CSXIncision - OP 权限安全管理配置文件
# ============================================================================

settings:
  # 调用来源白名单（第一层验证）
  filter:
    - "dragoncore"
  
  # 允许设置 OP 的玩家 UUID 列表（第二层验证）
  opUniqueId:
    - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"
```

### 参数详解

#### `settings.filter` - 调用来源白名单

| 属性       | 说明                         |
|----------|----------------------------|
| **类型**   | `List<String>`             |
| **默认值**  | `["dragoncore"]`           |
| **匹配策略** | 宽松匹配（类名包含关键字即认为可信，忽略大小写）   |
| **作用**   | 信任特定插件或系统的调用，直接放行而不进行第二层验证 |

**使用场景：**

- 信任的权限管理插件（如 LuckPerms、Essentials）
- 自定义的管理插件或脚本
- 服务器核心或框架的内部调用

**配置示例：**

```yaml
filter:
  - "LuckPerms"              # 匹配 LuckPerms 权限插件
  - "Essentials"             # 匹配 Essentials 核心插件
  - "com.myplugin"           # 匹配自定义插件的所有类
  - "org.bukkit.craftbukkit" # 匹配 Bukkit 内部调用
```

#### `settings.opUniqueId` - 玩家 UUID 白名单

| 属性       | 说明                                                   |
|----------|------------------------------------------------------|
| **类型**   | `List<String>`                                       |
| **默认值**  | `["65bc4587-4ef0-3181-9a1a-b764c84f7e4f"]`           |
| **匹配策略** | 精确匹配（UUID 字符串必须完全相等）                                 |
| **格式要求** | 标准 UUID v4 格式：`xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx` |
| **作用**   | 只有 UUID 在此列表中的玩家才能被授予 OP 权限                          |

**获取玩家 UUID 的方法：**

1. **游戏内命令**
   ```
   /minecraft:execute as <玩家名> run data get entity @s UUID
   ```

2. **查看服务器日志**
    - 位置：`logs/latest.log`
    - 搜索：玩家首次登录时的记录

3. **在线工具**
    - [MCUUID](https://mcuuid.net/)
    - [NameMC](https://namemc.com/)

**配置示例：**

```yaml
opUniqueId:
  - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"  # 服主的 UUID
  - "a1b2c3d4-e5f6-7890-abcd-ef1234567890"  # 主管理员的 UUID
  - "b2c3d4e5-f6a7-8901-bcde-f12345678901"  # 副管理员的 UUID
```

### 最佳实践建议

#### ✅ 推荐操作

- 定期审查白名单，移除不再使用的插件
- 遵循最小权限原则，只添加必要的管理员
- 至少保留一个服主 UUID，避免无法恢复权限
- 定期检查拦截日志，发现异常操作及时处理

#### ⚠️ 注意事项

- 留空字符串 `""` 表示禁用第一层验证（不推荐，会降低性能）
- UUID 格式必须是标准格式，否则无法匹配
- 如果两层验证都未通过，操作将被拦截并输出详细日志

#### ❌ 禁止操作

- 不要将普通玩家的 UUID 添加到白名单
- 不要随意添加未经验证的插件到 filter
- 不要删除所有 UUID，导致无法授予 OP 权限

---

## 🏗️ 架构设计

### 分层包结构

CSXIncision 采用**企业级分层架构**，实现高内聚低耦合的设计目标：

```
csx.incision
├── CSXIncisionPlugin.kt                    # 🚀 插件入口层
├── config/
│   └── ConfigUtils.kt                      # ⚙️ 配置管理层
├── core/
│   └── OpPermissionValidator.kt            # 🔐 核心业务层
└── interceptor/
    └── OpPermissionInterceptor.kt          # 🛡️ 拦截器层
```

### 职责划分

| 层级        | 包名                         | 职责               | 关键类                       |
|-----------|----------------------------|------------------|---------------------------|
| **插件入口层** | `csx.incision`             | 插件生命周期管理、初始化配置系统 | `CSXIncisionPlugin`       |
| **配置管理层** | `csx.incision.config`      | 配置文件加载、热重载管理     | `ConfigUtils`             |
| **核心业务层** | `csx.incision.core`        | 执行双重白名单验证策略      | `OpPermissionValidator`   |
| **拦截器层**  | `csx.incision.interceptor` | 字节码注入入口、方法路由分发   | `OpPermissionInterceptor` |

### 设计原则

#### 🎯 单一职责原则（SRP）

每个类只负责一项核心功能：

- `OpPermissionInterceptor`：仅负责字节码拦截和路由
- `OpPermissionValidator`：仅负责权限校验逻辑
- `ConfigUtils`：仅负责配置管理

#### 🔗 低耦合设计

- 层与层之间通过明确的接口交互
- 核心业务层不依赖框架特性，易于单元测试
- 配置访问通过统一的 `ConfigUtils` 抽象

#### 📦 高内聚设计

- 相关功能集中在同一模块
- 所有校验逻辑集中在 `OpPermissionValidator`
- 所有拦截点定义集中在 `OpPermissionInterceptor`

### 数据流图

```mermaid
graph TB
    A[Minecraft Server] -->|setOp/addOp/removeOp| B[OpPermissionInterceptor]
    B -->|委托验证| C[OpPermissionValidator]
    C -->|读取配置| D[ConfigUtils]
    D -->|config.yml| E[文件系统]
    C -->|第一层验证| F{调用来源白名单}
    F -->|通过| G[放行操作]
    F -->|未通过| H{玩家UUID白名单}
    H -->|通过| G
    H -->|未通过| I[拦截并记录日志]
```

### 拦截方法清单

#### Bukkit API 层（10个）

- `CraftPlayer#setOp`
- `CraftOfflinePlayer#setOp`
- `CraftHumanEntity#setOp`
- `CraftBlockCommandSender#setOp`
- `CraftConsoleCommandSender#setOp`
- `CraftEntity#setOp`
- `CraftFunctionCommandSender#setOp`
- `CraftMinecartCommandSender#setOp`
- `CraftRemoteConsoleCommandSender#setOp`
- `ProxiedNativeCommandSender#setOp`

#### NMS 层（2个）

- `PlayerList#addOp`
- `PlayerList#removeOp`

#### 接口层（1个）

- `ServerOperator#setOp`

---

## 💻 开发指南

### 代码规范

#### Kotlin 编码风格

- 遵循 [Kotlin 官方编码规范](https://kotlinlang.org/docs/coding-conventions.html)
- 使用 4 空格缩进
- 类名使用 PascalCase（如 `OpPermissionValidator`）
- 函数名使用 camelCase（如 `handleCraftPlayerSetOp`）
- 常量使用 UPPER_SNAKE_CASE

#### 注释规范

- 所有公共类和方法必须有 Javadoc 风格的注释
- 使用 HTML 标签（`<h2>`, `<ul>`, `<li>`）组织内容
- 包含 `@author`、`@version`、`@since`、`@see` 等标签
- 版本号严格跟随 `gradle.properties` 中的版本

**注释模板：**

```kotlin
/**
 * 类功能描述
 *
 * <h2>核心职责</h2>
 * <ul>
 *   <li>职责一</li>
 *   <li>职责二</li>
 * </ul>
 *
 * @author CSXFan_Meng
 * @version 1.0.0
 * @since 1.0.0
 * @see 相关类
 */
```

### 版本管理

#### 版本号规范

- 格式：`MAJOR.MINOR.PATCH`（如 `1.0.0`）
- 定义位置：`gradle.properties` 第 2 行
- 所有类的 `@version` 标签必须与此保持一致

#### 版本更新流程

1. 修改 `gradle.properties` 中的 `version`
2. 更新所有类的 `@version` 标签
3. 更新 `config.yml` 头部注释中的版本号
4. 提交 Git 并打标签

### 扩展开发

#### 添加新的拦截点

1. 在 `OpPermissionInterceptor` 中添加 `@Splice` 注解方法：

```kotlin
@Splice("method:目标类#目标方法(*)void")
fun newInterceptMethod(theatre: Theatre): Any? {
    return OpPermissionValidator.handleCraftPlayerSetOp(theatre, "newInterceptMethod")
}
```

2. 如需新的验证逻辑，在 `OpPermissionValidator` 中添加处理方法

#### 添加新的配置项

1. 在 `config.yml` 中添加配置项
2. 在 `ConfigUtils` 中添加访问方法（可选）
3. 在 `OpPermissionValidator` 中使用新配置

### 调试技巧

#### 启用调试模式

在 `build.gradle.kts` 中已启用：

```kotlin
taboolib {
    env {
        debug = true  // 启用调试输出
    }
}
```

#### 查看拦截日志

拦截操作会在控制台输出：

```
[安全拦截] craftPlayerSetOp(参数:true): 玩家名[Steve] 玩家UUID[xxx-xxx-xxx]
[调用栈追踪]
    at com.example.Plugin.someMethod(Plugin.java:123)
    at org.bukkit.command.CommandExecutor.onCommand(...)
    ...
```

---

## 📊 技术栈

### 核心技术

| 技术                | 版本     | 用途                 |
|-------------------|--------|--------------------|
| **Kotlin**        | 1.9.25 | 主要编程语言             |
| **TabooLib**      | 6.3.0  | Minecraft 插件开发框架   |
| **Incision**      | 内置     | 字节码注入模块            |
| **Minecraft NMS** | 1.12.2 | 原生 Minecraft 服务器接口 |
| **Gradle**        | 7.0+   | 构建工具               |
| **JVM**           | 1.8+   | 运行环境               |

### 依赖管理

```kotlin
dependencies {
    // TabooLib 模块
    taboo("ink.ptms:um:1.2.1")
    taboo("top.maplex.arim:Arim:1.3.12")
    
    // Minecraft NMS
    compileOnly("ink.ptms:nms-all:1.0.0")
    compileOnly("ink.ptms.core:v12004:12004:mapped")
    compileOnly("ink.ptms.core:v12004:12004:universal")
    
    // 本地库
    compileOnly(fileTree("libs"))
}
```

### 构建配置

- **目标 JVM**: 1.8
- **Kotlin 语言版本**: 2.0
- **编码**: UTF-8
- **增量编译**: 已启用

---

## 🤝 贡献指南

### 提交流程

1. Fork 本仓库
2. 创建特性分支 (`git checkout -b feature/AmazingFeature`)
3. 提交更改 (`git commit -m 'Add some AmazingFeature'`)
4. 推送到分支 (`git push origin feature/AmazingFeature`)
5. 开启 Pull Request

### 代码审查要点

- ✅ 遵循 Kotlin 编码规范
- ✅ 完整的 Javadoc 注释
- ✅ 版本号与 `gradle.properties` 一致
- ✅ 无编译错误和警告
- ✅ 保持分层架构清晰

---

## 📄 许可证

本项目采用 **MIT 许可证**。详情请参阅 [LICENSE](LICENSE) 文件。

---

## 👤 作者

**CSXFan_Meng**

- GitHub: [@CSXFan_Meng](https://github.com/CSXFan_Meng)

---

## 🙏 致谢

- [TabooLib](https://taboolib.net/) - 强大的 Minecraft 插件开发框架
- [Incision Module](https://taboolib.net/module/incision) - 字节码注入技术支持
- Minecraft 社区 - 提供优秀的游戏平台

---

## 📞 支持与反馈

- 🐛 **报告问题**: [GitHub Issues](https://github.com/your-repo/CSXIncision/issues)
- 💬 **讨论交流**: [GitHub Discussions](https://github.com/your-repo/CSXIncision/discussions)
- 📧 **邮件联系**: your-email@example.com

---

<div align="center">

**⭐ 如果这个项目对您有帮助，请给我们一个 Star！**

Made with ❤️ by CSXFan_Meng

</div>
