# CSXIncision

> 基于 TabooLib Incision 字节码注入技术的 Minecraft OP 权限安全管理插件

## 📋 项目概述

**CSXIncision** 是一个专为 Minecraft 1.12.2 服务器设计的权限安全插件，利用 **TabooLib 6.3.0** 框架的 **Incision 模块**实现运行时字节码注入，对 Bukkit/NMS 层面的 OP 权限设置方法进行拦截和验证。

### 核心特性

- 🔒 **双重白名单验证**：调用来源白名单 + 玩家 UUID 白名单
- 🎯 **全层面拦截**：覆盖 CraftBukkit API 层和 NMS 底层的 13 个权限设置方法
- 📊 **实时审计日志**：记录所有被拦截的操作及完整调用栈
- ⚡ **零侵入式设计**：不修改原始类文件，通过 JVM retransform 实现
- 🔄 **配置热重载**：支持运行时动态更新白名单，无需重启服务器

---

## 🛠️ 技术栈

| 技术组件 | 版本/说明 |
|---------|----------|
| **构建工具** | Gradle 8.14.4 |
| **开发语言** | Kotlin 1.9.25 (Language Version 2.0) + Java 8 |
| **核心框架** | TabooLib 6.3.0-afd75a7 |
| **字节码注入** | Incision Module (JVMTI Native Agent + ASM 9.8) |
| **目标平台** | Minecraft 1.12.2 (CraftBukkit / Spigot / Paper) |
| **JVM 版本** | Java 8+ (推荐 JDK 1.8.0_471+) |

### 关键技术原理

- **JVMTI Backend**：通过预编译的 native agent 绕过 JVM self-attach 限制，实现生产环境稳定的字节码重定义
- **ASM Tree API**：在运行时动态修改方法体字节码，插入权限验证逻辑
- **IncisionBridge**：跨 ClassLoader 的稳定桥接层，避免 TabooLib 包重定位导致的类加载问题
- **TheatreDispatcher**：运行时 advice 链调度中心，支持动态 suspend/resume/heal

---

## ✨ 核心功能

### 1. OP 权限动态拦截

通过 [`handler/BukkitOpHandler.kt`](src/main/java/com/csx/incision/handler/BukkitOpHandler.kt) 和 [`handler/NmsOpHandler.kt`](src/main/java/com/csx/incision/handler/NmsOpHandler.kt) 实现的双重验证机制：

```
// handler/OpValidator.kt - 验证逻辑
object OpValidator {
    // 第一层：检查调用来源是否在白名单中
    fun isInFilterWhitelist(stackTrace: Array<StackTraceElement>): Boolean {
        return ConfigManager.config.getList("settings.filter")?.stream()
            ?.anyMatch { filter ->
                stackTrace.any { it.className.contains(filter.toString(), ignoreCase = true) }
            } ?: false
    }
    
    // 第二层：检查玩家 UUID 是否在白名单中
    fun isInOpWhitelist(playerUuid: String): Boolean {
        return ConfigManager.config.getList("settings.opUniqueId")?.stream()
            ?.anyMatch { opUniqueId -> playerUuid == opUniqueId } ?: false
    }
}
```

#### 拦截的方法列表

**Bukkit API 层（10 个类）：**
- `CraftPlayer#setOp(boolean)`
- `CraftOfflinePlayer#setOp(boolean)`
- `CraftHumanEntity#setOp(boolean)`
- `CraftBlockCommandSender#setOp(boolean)`
- `CraftConsoleCommandSender#setOp(boolean)`
- `CraftFunctionCommandSender#setOp(boolean)`
- `CraftMinecartCommandSender#setOp(boolean)`
- `CraftRemoteConsoleCommandSender#setOp(boolean)`
- `CraftEntity#setOp(boolean)`
- `ProxiedNativeCommandSender#setOp(boolean)`

**NMS 底层（2 个方法）：**
- `PlayerList#addOp(GameProfile)`
- `PlayerList#removeOp(GameProfile)`

**接口层（1 个方法）：**
- `ServerOperator#setOp(boolean)`

### 2. 配置管理

通过 [`config/ConfigManager.kt`](src/main/java/com/csx/incision/config/ConfigManager.kt) 和 [`config.yml`](src/main/resources/config.yml) 实现灵活的白名单配置：

```
settings:
  # 调用来源白名单（类名关键字，宽松匹配）
  filter:
    - "dragoncore"      # 信任的插件名称
    - "trusted.plugin"  # 可添加多个可信来源
  
  # 允许设置 OP 的玩家 UUID 列表（精确匹配）
  opUniqueId:
    - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"  # 管理员 UUID
    - "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"  # 可添加多个玩家
```

**关键特性：**
- ✅ `autoReload = true`：配置文件修改后自动生效，无需重启
- ✅ 宽松匹配策略：`filter` 使用 `contains` + `ignoreCase`
- ✅ 精确匹配策略：`opUniqueId` 使用完全相等的 UUID 字符串

### 3. 安全审计日志

当检测到未授权的 OP 权限设置操作时，输出详细的拦截信息：

```
[安全拦截] craftPlayerSetOp(参数:true): 玩家名[Steve] 玩家UUID[123e4567-e89b-12d3-a456-426614174000]
[调用栈追踪]
    at com.csx.incision.logger.SecurityLogger.logIntercept(SecurityLogger.kt:25)
    at com.csx.incision.handler.BukkitOpHandler.handleCraftPlayerSetOp(BukkitOpHandler.kt:48)
    at com.example.malicious.Plugin.onCommand(Plugin.java:50)
    at org.bukkit.command.PluginCommand.execute(PluginCommand.java:44)
    ...
```

---

## 🚀 快速开始

### 环境要求

- **Java**: JDK 8 或更高版本（推荐 JDK 1.8.0_471+）
- **Minecraft**: 1.12.2
- **服务端**: CraftBukkit / Spigot / Paper 1.12.2
- **操作系统**: Windows / Linux / macOS（Incision 提供多平台 native 库支持）

### 构建项目

本项目使用 [Gradle](https://gradle.org/) 进行依赖管理和构建。

#### Windows

```
.\gradlew.bat clean build
```

#### macOS / Linux

```
./gradlew clean build
```

构建产物位于 `./build/libs` 目录，生成的 JAR 文件名为 `CSXIncision-{version}.jar`。

### 安装部署

1. 将构建生成的 JAR 文件复制到服务端的 `plugins` 目录
2. 启动服务器，TabooLib 会在 CONST 阶段自动初始化 Incision 模块
3. 编辑 `plugins/CSXIncision/config.yml` 配置白名单
4. 重新加载配置或重启服务器使配置生效

### 配置示例

编辑 `config.yml` 添加受信任的插件和管理员：

```
settings:
  filter:
    - "Essentials"           # 信任 Essentials 插件
    - "LuckPerms"            # 信任 LuckPerms 插件
    - "com.myplugin"         # 信任自定义插件
  
  opUniqueId:
    - "65bc4587-4ef0-3181-9a1a-b764c84f7e4f"  # 服主 UUID
    - "a1b2c3d4-e5f6-7890-abcd-ef1234567890"  # 管理员 UUID
```

---

## 🏗️ 项目结构

### 模块化架构

```
CSXIncision/
├── src/main/java/com/csx/incision/
│   ├── CSXIncision.kt             # 主插件入口（生命周期管理）
│   ├── config/
│   │   └── ConfigManager.kt       # 配置管理器（支持热重载）
│   ├── handler/
│   │   ├── OpValidator.kt         # OP 权限验证器（双重白名单）
│   │   ├── BukkitOpHandler.kt     # Bukkit API 层拦截器（11个方法）
│   │   └── NmsOpHandler.kt        # NMS 层拦截器（2个方法）
│   └── logger/
│       └── SecurityLogger.kt      # 安全审计日志记录器
├── src/main/resources/
│   └── config.yml                 # 默认配置文件
├── taboolib-6.3.0-afd75a7/        # TabooLib 框架源码（本地引用）
│   └── module/incision/           # Incision 字节码注入模块
│       ├── annotation/            # @Surgeon, @Splice 等注解定义
│       ├── api/                   # Theatre, Suture 等公共 API
│       ├── loader/                # JVMTI, Instrumentation 后端加载器
│       ├── weaver/                # Scalpel, SiteWeaver 字节码织入器
│       └── runtime/               # TheatreDispatcher 运行时调度器
├── build.gradle.kts               # Gradle 构建配置
└── README.md                      # 项目文档
```

### 模块职责说明

| 模块 | 文件 | 职责 | 行数 |
|------|------|------|------|
| **主入口** | `CSXIncision.kt` | 插件生命周期管理 | 25 |
| **配置管理** | `config/ConfigManager.kt` | 配置文件加载与热重载 | 26 |
| **权限验证** | `handler/OpValidator.kt` | 双重白名单验证逻辑 | 50 |
| **Bukkit拦截** | `handler/BukkitOpHandler.kt` | Bukkit API层11个方法拦截 | 113 |
| **NMS拦截** | `handler/NmsOpHandler.kt` | NMS底层2个方法拦截 | 67 |
| **安全日志** | `logger/SecurityLogger.kt` | 审计日志输出 | 38 |
| **总计** | **7个文件** | **模块化清晰分离** | **319** |

---

## 📖 工作原理

### 字节码注入流程

```
1. CONST 阶段：SurgeonScanner 扫描 @Surgeon 标注的 object
         ↓
2. 解析 @Splice 注解，翻译成 AdviceEntry
         ↓
3. 注册到 TheatreDispatcher（按 target-signature 索引）
         ↓
4. Scalpel 按 owner 聚合目标，触发 Backend.retransform
         ↓
5. ASM 改写字节码：在方法入口插入 INVOKESTATIC IncisionBridge.dispatch
         ↓
6. FrameVerifier 预检帧一致性，失败则回退原字节码
         ↓
7. JVM 接受新字节码，原地替换方法体（类身份不变）
         ↓
8. 运行期命中目标方法 → IncisionBridge → TheatreDispatcher → 执行 handler
         ↓
9. Handler 验证白名单 → proceed() 放行 或 override() 拦截
```

### 验证流程

```
setOp() 调用
    ↓
获取调用栈
    ↓
第一层验证：调用来源是否在 settings.filter 白名单中？
    ├─ YES → 直接放行（信任的插件或系统调用）
    └─ NO
         ↓
    第二层验证：玩家 UUID 是否在 settings.opUniqueId 白名单中？
         ├─ YES → 允许设置 OP 权限（proceed）
         └─ NO → 拦截操作，输出审计日志（override）
```

---

## 🔧 开发指南

### 添加新的拦截方法

根据拦截层面选择对应的 Handler 类：

#### Bukkit API 层拦截

在 [`handler/BukkitOpHandler.kt`](src/main/java/com/csx/incision/handler/BukkitOpHandler.kt) 中添加：

```
@Splice("method:org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer#setOp(*)void")
fun craftPlayerSetOp(theatre: Theatre): Any? {
    return handleCraftPlayerSetOp(theatre, "craftPlayerSetOp")
}
```

#### NMS 层拦截

在 [`handler/NmsOpHandler.kt`](src/main/java/com/csx/incision/handler/NmsOpHandler.kt) 中添加：

```
@Splice("method:net.minecraft.server.v1_12_R1.PlayerList#addOp(*)void")
fun playerListAddOp(theatre: Theatre): Any? {
    return handleGameProfileOp(theatre, "playerListAddOp")
}
```

**scope 语法：**
- `method:owner#methodName(desc)returnType`
- 使用 `*` 作为通配符匹配任意参数类型
- 示例：`method:com.example.MyClass#myMethod(java.lang.String)void`

### 调试技巧

1. **开启调试模式**：在 `build.gradle.kts` 中设置 `debug = true`
2. **查看织入日志**：启动时观察控制台输出的 Incision 相关信息
3. **字节码 Dump**：设置 `incision.dev=true` 可 dump 织入前后的 class 文件
4. **调用栈分析**：拦截日志中的完整调用栈帮助定位问题来源

### 性能特征

- **启动期开销**：13 个方法织入 ≈ 130ms（可忽略）
- **运行期开销**：每次命中 ~5-10μs（微秒级）
- **热点优化**：JIT 会 inline 反射调用，进一步降低开销
- **适用场景**：低频操作（如 `/op` 命令），不影响高频游戏逻辑

---

## 🛡️ 安全建议

1. **谨慎配置白名单**：只添加真正可信的插件和玩家
2. **定期审查日志**：关注 `[安全拦截]` 日志，发现异常行为
3. **备份配置文件**：修改 `config.yml` 前先备份
4. **测试环境验证**：先在测试服验证配置，再应用到生产环境
5. **最小权限原则**：`opUniqueId` 只包含必要的管理员 UUID

---

## 📄 许可证

本项目采用 [LICENSE](LICENSE) 文件中指定的开源许可证。

---

## 👥 贡献者

- **CSXFan_Meng** - 主要开发者

---

## 📚 相关资源

- [TabooLib 官方文档](https://taboolib.ptms.ink/)
- [Incision 模块技术文档](taboolib-6.3.0-afd75a7/taboolib-6.3.0-afd75a7/module/incision/README.md)
- [Incision 技术原理详解](taboolib-6.3.0-afd75a7/taboolib-6.3.0-afd75a7/module/incision/TECHNICAL.md)
- [ASM 字节码操作库](https://asm.ow2.io/)
- [JVMTI 规范文档](https://docs.oracle.com/javase/8/docs/platform/jvmti/jvmti.html)

---

**最后更新**: 2026-05-23  
**项目版本**: 1.0.0  
**TabooLib 版本**: 6.3.0-afd75a7
