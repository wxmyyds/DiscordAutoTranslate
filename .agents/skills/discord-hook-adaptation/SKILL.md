---
name: discord-hook-adaptation
description: 为新的 Discord Android versionCode 定位、实现和核验原生 Hook 点及论坛 Hermes/Metro 映射。
---

# Discord Hook 点适配

## 选择版本实现

从目标 APK 或安装信息确认 `com.discord` 的 versionCode。只用与该 APK 对应的 Smali；旧版本只能参考结构。以 `app/src/main/java/io/github/wxmyyds/discordautotranslate/` 为起点，在 `versions/Discord<versionCode>.java` 独立实现 `DiscordVersion`，加入 `DiscordVersions`。同一原生版本新增 OTA 时只补该版本的前端包映射。

## 核实原生入口

按调用点追到实际声明，记录完整类名、方法名（含 Kotlin 后缀）、静态性、返回类型、参数类型及顺序。每个 `method(...)` 必须唯一命中；参数索引不含 receiver，排除 bridge 转发重载。用 `d.hook` 声明目标和参数语义，在 `install` 登记对应 Hook 组。

| Hook 点 | 核验内容 |
|---|---|
| `message.bind` | 消息 ID、频道、GuildId、正文和编辑时间；Loaded 引用类、引用消息、systemContent 及回复预览字段链 |
| `message.render`、`message.textConversion` | View、content、ID 和 context 参数，私有测量 TextView 的无参 getter，正文与回复是否在绑定作用域内转换 |
| `embed.bind` | 模型和 ID 来自参数还是 accessory，宿主是 receiver 还是字段，标题、描述与字段名值的类型 |
| `poll.bind`、`poll.answerBind` | 完整答案列表、消息和答案 ID、adapter、holder、文字与图片两类 binding 的字段路径；按题目和选项的真实文本类型配置 `textSource` |
| 投票文本写入 | `raw` 核对 `poll.textSet`、`poll.accessibilitySet` 的 receiver、参数及同步位置；`structured` 核对题目、文字答案和图片说明是否在各自绑定内同步调用 `message.textConversion`，核实源对象和消息 ID，不重复登记 setter |

核对 `types`、`accessors`、`fields` 和 `members` 的声明类型与继承关系。结构节点核对 Primitive、Annotated、Text 构造器和容器 copy/componentN 或 nodeConstructors。点击核对宿主 span 的父类、接口、构造器、callback、mask；刷新核对 holder、adapter、位置、observable 与绑定缓存字段。

## 核实论坛入口

1. `forum.assets`、`forum.file`：沿 JSBundleLoader 的实际工厂核对 loadScript、路径和 context 字段、委托 loadSplitBundleFromFile 及主包调用顺序。
2. 分别检查 APK 的 `assets/index.android.bundle` 和设备实际加载的 OTA 完整包。核对 Hermes magic、偏移 8 的小端字节码版本和偏移 12 开始的 20 字节 source hash，以原字节顺序的 40 位小写十六进制作为 `bundles` 键。不可用 OTA 目录名、APK 哈希或版本号代替。
3. 从 Metro `__d(factory, id, dependencyMap)` 追踪工厂、依赖、导出和 JSX 属性。记录注册 ID，不能用函数索引或对旧编号统一加偏移。核实 `react/native/jsx`、频道仓库 `channels` 和 MarkupText 的 `markup`。
4. 逐个核实 `post` 的 ConnectedForumPost 列表/网格分支、`gridHeader/listBody` 的标题、`preview` 的可见 Text.children、`beginning` 的 ChatBeginningRowThread 和 `header/shared` 的导航标题。确认 isForumPost、id、guild_id、parent_id；不要将通话标题或聊天链接预览当成帖子标题。
5. `forum.request`：核实 NativeCacheModule 实现、getItem(String,Promise)、Promise.resolve、getReactApplicationContext 和 emitDeviceEvent。对照 `ForumHooks` 与 `forum.js` 检查两侧协议。

若签名、异步作用域或组件协议无法表达，指出具体阻塞的调用点，不复制旧映射或删减必需入口。
