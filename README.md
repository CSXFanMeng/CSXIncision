# CSXIncision

<div align="center">

[![Version](https://img.shields.io/badge/version-1.0.0-blue.svg)](gradle.properties)
[![Kotlin](https://img.shields.io/badge/kotlin-1.9.25-purple.svg)](build.gradle.kts)
[![TabooLib](https://img.shields.io/badge/taboolib-6.5.0--3d05d45-green.svg)](build.gradle.kts)
[![Minecraft](https://img.shields.io/badge/minecraft-1.8--26.3-brightgreen.svg)](#-快速开始)
[![License](https://img.shields.io/badge/license-MIT-orange.svg)](LICENSE)

**基于 TabooLib Incision 字节码注入技术的 Minecraft OP 权限安全拦截插件**

[功能特性](#-功能特性) • [快速开始](#-快速开始) • [配置指南](#-配置指南) • [架构设计](#-架构设计) • [开发指南](#-开发指南)

</div>

---

## 📋 项目概述

CSXIncision 是面向 Bukkit 系列服务端的 OP 权限管理插件。它用 **TabooLib Incision** 在 JVM 层拦截在线和离线玩家的 `setOp`，以及服务端玩家列表的 OP 授予和撤销方法。目标方法根据运行中的服务端实现解析。

### 🎯 核心功能

- ✅ **字节码级别拦截**：覆盖玩家 Bukkit API 和服务端 OP 授予、撤销路径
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

| 特性 | 说明 |
| --- | --- |
| **跨版本拦截** | 从当前核心解析玩家 API 和 NMS 的具体方法 |
| **启动检查** | 分别报告 OP 授予和撤销切点的织入结果 |
| **来源匹配** | 支持原有类名关键字匹配，也可按 Bukkit 插件名称精确匹配 |
| **UUID 匹配** | 调用来源未命中时，按玩家 UUID 精确匹配 |
| **安全审计** | 记录来源命中的规则，拦截时输出调用栈 |
| **热重载** | 配置修改后无需重启服务器 |

---

## 🚀 快速开始

### 环境要求

- **构建 JDK** 为 17 或更高版本。
- **服务端 Java** 由目标核心决定，插件字节码目标为 Java 8。
- **Gradle** 使用仓库自带的 Gradle Wrapper。
- **Minecraft** 范围为 TabooLib 6.5 支持的 Bukkit 系列版本，从 1.8 到 26.3。具体小版本见 [TabooLib 的版本表](https://github.com/TabooLib/taboolib/blob/3d05d45978cc6f32b88c9de121a75b7493ae5369/module/bukkit-nms/src/main/kotlin/taboolib/module/nms/MinecraftVersion.kt#L89)。
- **TabooLib** 版本为 `6.5.0-3d05d45`，由插件内置的启动器加载共享运行时。
- **TabooLib Gradle 插件** 版本为 `3.0.4`。

### 编译项目

```bash
# 克隆仓库
git clone https://github.com/CSXFanMeng/CSXIncision.git
cd CSXIncision

# 编译项目（Windows）
gradlew.bat clean build

# 编译项目（Linux/Mac）
./gradlew clean build
```

编译完成后，生成的插件文件位于：`build/libs/CSXIncision-1.0.0.jar`

### 安装部署

Incision 需要可用的 JVM 类重转换后端。动态附加受限的环境可在启动时使用标准 `-javaagent` 预装 Instrumentation。兼容性测试使用 Byte Buddy Agent `1.17.8`。[Byte Buddy Agent](https://central.sonatype.com/artifact/net.bytebuddy/byte-buddy-agent/1.17.8)

1. **配置白名单**

   编辑 `plugins/CSXIncision/config.yml`，添加可信插件和管理员 UUID：
   ```yaml
   settings:
     filter:
       - "LuckPerms"
       - "Essentials"
     opUniqueId:
       - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"  # 服主 UUID
   ```

2. **重载配置**
   ```bash
   # 修改配置后无需重启，插件会自动热重载
   ```

---

## 📖 配置指南

### 配置文件结构

```yaml
# ============================================================================
# CSXIncision - OP 权限安全管理配置文件
# ============================================================================

settings:
  sourceMatchMode: legacy

  # 调用来源白名单（第一层验证）
  filter:
    - "dragoncore"

  # 允许设置 OP 的玩家 UUID 列表（第二层验证）
  opUniqueId:
    - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"
```

### 参数详解

#### `settings.sourceMatchMode` 与 `settings.filter`

| 模式 | `filter` 匹配方式 |
| --- | --- |
| `legacy` | 调用栈类名包含规则中的关键字，忽略大小写。旧配置缺少模式时使用此模式。 |
| `plugin` | 通过实际调用类的类加载器确定最近的 Bukkit 调用插件，并按插件描述中的完整名称匹配，区分大小写。 |

启用精确匹配时，将原有关键字替换为插件描述中的名称。

```yaml
settings:
  sourceMatchMode: plugin
  filter:
    - "LuckPerms"
    - "Essentials"
```

两种模式都按列表顺序取第一个命中的非空规则。来源无法归属、未命中、列表为空或模式值无法识别时，继续核对 `opUniqueId`。同步委托调用按实际执行 OP 操作的最近调用插件归属。

#### `settings.opUniqueId` - 玩家 UUID 白名单

| 属性 | 说明 |
| --- | --- |
| **类型** | `List<String>` |
| **默认值** | `["65bc4587-4ef0-3181-9a1a-b764c84f7e4f"]` |
| **匹配策略** | UUID 字符串精确匹配 |
| **格式要求** | 使用服务端识别的 UUID（`xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx`） |
| **作用** | 调用来源未命中时，按目标 UUID 决定是否允许授予或撤销 OP |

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

- 空白关键词会被忽略。使用 `filter: []` 可只按目标 UUID 判定。
- UUID 格式必须是标准格式，否则无法匹配
- 如果两层验证都未通过，操作将被拦截并输出详细日志

#### ❌ 禁止操作

- 不要将普通玩家的 UUID 添加到白名单
- 不要随意添加未经验证的插件到 filter
- 不要删除所有 UUID，导致无法授予 OP 权限

---

## 🏗️ 架构设计

### 分层包结构

```
csx.incision
├── CSXIncisionPlugin.kt                    # 🚀 插件入口层
├── config/
│   └── ConfigUtils.kt                      # ⚙️ 配置管理层
├── core/
│   └── OpPermissionValidator.kt            # 🔐 核心业务层
└── interceptor/
    ├── OpPermissionInterceptor.kt          # 注册和清理 Incision 切点
    └── OpTargets.kt                        # 解析当前核心的 Bukkit 和 NMS 方法
```

### 职责划分

| 层级 | 包名 | 职责 | 关键类 |
| --- | --- | --- | --- |
| **插件入口层** | `csx.incision` | 加载时注册切点，停用时清理 | `CSXIncisionPlugin` |
| **配置管理层** | `csx.incision.config` | 配置文件加载和热重载 | `ConfigUtils` |
| **核心业务层** | `csx.incision.core` | 按调用来源和玩家 UUID 校验 | `OpPermissionValidator` |
| **拦截器层** | `csx.incision.interceptor` | 解析当前核心的方法并注册切点 | `OpPermissionInterceptor`、`OpTargets` |

### 设计原则

#### 🎯 单一职责原则（SRP）

每个类只负责一项核心功能：

- `OpPermissionInterceptor`：仅负责字节码拦截和路由
- `OpPermissionValidator`：仅负责权限校验逻辑
- `ConfigUtils`：仅负责配置管理

#### 🔗 低耦合设计

- 层与层之间通过明确的接口交互
- 规则通过 Incision 的 `Theatre` 读取目标坐标并控制方法执行
- 配置访问通过统一的 `ConfigUtils` 抽象

#### 📦 高内聚设计

- 相关功能集中在同一模块
- 所有校验逻辑集中在 `OpPermissionValidator`
- 具体拦截点由 `OpTargets` 解析，`OpPermissionInterceptor` 负责注册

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

### 拦截点解析

- Bukkit 路径从当前 `CraftServer` 所在包得到在线和离线玩家实现，注册可执行的 `setOp(boolean)`。
- NMS 路径从 `CraftServer#getHandle` 得到玩家列表类型。对已知方法名直接识别操作，对混淆方法沿 `setOp(true)` 和 `setOp(false)` 的字节码分支查找调用。
- 旧版身份参数为 `GameProfile`，较新的服务端使用 `NameAndId`。两条路径最终按 UUID 应用同一规则。
- OP 放行通过空分派结果继续执行宿主类中的原方法体。TabooLib `6.5.0-3d05d45` 在定义同名重载的伴生类时可能记录 `Duplicate method name "op$body"`。`/csxincision status` 可分别确认授予和撤销的入口织入情况。

### 查看切点状态

启动日志分别报告 OP 授予和撤销切点。控制台或拥有 `csxincision.status` 权限的玩家可运行 `/csxincision status`。权限默认授予 OP。命令只读取最近一次安装检查的结果，包含 Bukkit、NMS 切点数量、检查时间和未确认项。

启动日志与命令均输出 `OP_HOOK` 记录，`operation` 为 `GRANT` 或 `REVOKE`，`checkedAt` 使用 UTC 时间。检查同时核对重转换后的方法入口和本插件的分派条目。

| `status` | 含义 |
| --- | --- |
| `ACTIVE` | 该操作的 Bukkit 和 NMS 切点均已确认生效 |
| `PARTIAL` | 已确认至少一个切点生效，覆盖仍有缺口或未确认项 |
| `INACTIVE` | 已确认本次检查的目标均未生效 |
| `UNVERIFIED` | 尚无已确认生效的切点，且存在无法核实的目标 |
| `NOT_CHECKED` | 当前没有安装检查结果 |

`OP_HOOK_DETAIL` 补充固定的 `reason` 和适用的方法签名。已织入的切点继续执行白名单规则。停用时由 Incision 恢复方法并清理分派条目，控制台会记录恢复结果。

---

## 💻 开发指南

### 代码规范

#### Kotlin 编码风格

- 遵循 [Kotlin 官方编码规范](https://kotlinlang.org/docs/coding-conventions.html)
- 使用 4 空格缩进
- 类名使用 PascalCase（如 `OpPermissionValidator`）
- 函数名使用 camelCase（如 `playerListCalls`）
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

扩展目标发现时，在 `OpTargets` 中取得当前核心的真实方法签名。`OpPermissionInterceptor` 使用 Incision DSL 注册该方法并将目标身份交给 `OpPermissionValidator`。通过允许和拒绝两类操作验证实际 OP 状态。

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
        debug.set(true)  // 启用调试输出
    }
}
```

#### 查看拦截日志

来源白名单放行时，`OP_SOURCE_MATCH` 会写入匹配模式、从 1 开始的规则序号、规则值、实际来源和切点签名。一次操作经过 Bukkit 与 NMS 两层切点时，两层可分别记录命中。

```text
OP_SOURCE_MATCH mode=plugin ruleIndex=2 rule="Essentials" source="Essentials" target=org/bukkit/craftbukkit/entity/CraftPlayer.setOp(Z)V
```

拦截操作会在控制台输出：

```
[安全拦截] org.bukkit.craftbukkit.entity.CraftPlayer#setOp: 玩家名[Steve] 玩家UUID[xxx-xxx-xxx]
[调用栈追踪]
    at com.example.Plugin.someMethod(Plugin.java:123)
    at org.bukkit.command.CommandExecutor.onCommand(...)
    ...
```

---

## 📊 技术栈

### 核心技术

| 技术 | 版本 | 用途 |
| --- | --- | --- |
| **Kotlin** | 1.9.25 | 主要编程语言 |
| **TabooLib** | 6.5.0-3d05d45 | Minecraft 插件共享运行时 |
| **TabooLib Gradle 插件** | 3.0.4 | 解析模块、生成入口和打包 |
| **Incision** | TabooLib 模块 | 字节码织入 |
| **Minecraft NMS** | 随运行环境 | 从当前核心解析 OP 方法和玩家身份 |
| **Gradle** | 8.14.5 | 仓库 Wrapper 版本 |
| **JVM** | Java 8 字节码 | 服务端按核心要求选择运行 JVM |

### 依赖管理

```kotlin
dependencies {
    compileOnly("org.ow2.asm:asm:9.8")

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

## 📄 许可证

本项目采用 **MIT 许可证**。详情请参阅 [LICENSE](LICENSE) 文件。

---

## 👤 作者

**CSXFan_Meng**

- GitHub: [@CSXFan_Meng](https://github.com/CSXFan_Meng)

---

## 📞 支持与反馈

- 🐛 **报告问题**: [GitHub Issues](https://github.com/CSXFanMeng/CSXIncision/issues)
- 💬 **讨论交流**: [GitHub Discussions](https://github.com/CSXFanMeng/CSXIncision/discussions)
- 📧 **邮件联系**: csxhyfanmeng@qq.com

---

<div align="center">

**⭐ 如果这个项目对您有帮助，请给我们一个 Star！**

Made with ❤️ by CSXFan_Meng

</div>
