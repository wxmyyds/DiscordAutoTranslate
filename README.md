# Discord AutoTranslate

<p align="center">面向 Discord Android 的 LSPosed 翻译模块<br/>译文直接显示在原生消息界面中，保留 Markdown、代码、提及、投票与论坛排版。</p>

<p align="center">
  <strong>简体中文</strong>
  &nbsp;&nbsp;|&nbsp;&nbsp;
  <a href="README.en.md"><strong>English</strong></a>
</p>

<p align="center">
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/wxmyyds/DiscordAutoTranslate?style=flat-square&logo=github" /></a>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/wxmyyds/DiscordAutoTranslate?style=flat-square" /></a>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest"><img alt="Downloads" src="https://img.shields.io/github/downloads/wxmyyds/DiscordAutoTranslate/total?style=flat-square" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="LibXposed API 102" src="https://img.shields.io/badge/LibXposed-API%20102-5865F2?style=flat-square" />
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/blob/main/LICENSE"><img alt="License" src="https://img.shields.io/github/license/wxmyyds/DiscordAutoTranslate?style=flat-square" /></a>
</p>

<p align="center">
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest">下载最新版</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Xposed-Modules-Repo/io.github.wxmyyds.discordautotranslate">LSPosed 模块仓库</a>
  &nbsp;·&nbsp;
  <a href="#支持的-discord-版本">支持版本</a>
  &nbsp;·&nbsp;
  <a href="#安装与设置">安装与设置</a>
  &nbsp;·&nbsp;
  <a href="#隐私与排障">隐私与排障</a>
</p>

---

## 功能

- **消息与富 Embed**：自动翻译消息正文及富 Embed，消息编辑后重新处理。图标显示加载、译文、原文与失败状态，点击切换原文/译文，失败时点击手动重试。
- **回复预览**：沿用被引用消息已有的译文与显示状态，不额外发起翻译请求。
- **投票卡片**：投票标题旁提供切换按钮，整张卡片在原文与译文间切换，选项、图片与投票功能不受影响；图片选项仅翻译无障碍描述。
- **论坛频道**：帖子卡片翻译标题与可见正文预览，右上角按钮切换整卡；帖子详情只翻译标题，不重复翻译首帖正文。
- **翻译服务**：支持模型翻译（OpenAI Compatible、OpenAI Responses、Anthropic Messages，可选择流式请求）与传统翻译（Google 网页翻译、Google 翻译 API）。
- **翻译范围**：可按服务器与频道配置翻译或不翻译规则；频道规则优先于服务器规则，未命中时使用默认策略。
- **排版保留**：翻译结果需与原文的 Markdown 结构、链接、表情、提及和代码节点逐一对应；结构不一致时拒绝替换并保留原文。

---

## 支持的 Discord 版本

下表列出当前源码支持的 Discord Android 版本。安装正式版前，请查看[对应版本的更新说明](https://github.com/wxmyyds/DiscordAutoTranslate/releases)确认兼容性。

| Discord Stable | `versionCode` | 已支持功能 | 安装包 |
| :---: | :---: | :--- | :---: |
| **340.13** | `340013` | 正文、回复预览、富 Embed、投票、论坛 | [OneDrive 下载](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQC_FsEpTW9pQYQTZZX4XrKJAUecfhaG98Q7V0cyTK1MIqg?e=QTqag5) |
| **352.17** | `352017` | 正文、回复预览、富 Embed、投票、论坛 | [OneDrive 下载](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQCbMILHoJWrQYp5eeZrkUTAAT85sbCHsOEhamnOonbWzCg?e=qh9gUL) |
| **359.24** | `359024` | 正文、回复预览、富 Embed、投票、论坛 | [OneDrive 下载](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQBjsobH6SdxQp9HJf9BMkEzAabtMUNNE0zCNjjlWDKcTs8) |

论坛功能按实际加载的前端资源（含已核实的 OTA 热更新包）精确匹配。Discord 下发尚未适配的前端包时，论坛功能会跳过，普通消息翻译不受影响。

---

## 翻译服务

切换 **模型翻译** 与 **传统翻译** 时，会保留各组的配置。使用模型翻译时，填写服务商提供的基础地址，无需追加具体接口路径。翻译失败时，模块不会自动改用其他服务。

| 分组 | 服务 | 接口地址 | API 密钥 | 流式请求 | 说明 |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **模型翻译** | OpenAI Compatible | 自定义基础地址 | 需要 | 支持 | 兼容 OpenAI 的服务 |
| **模型翻译** | OpenAI Responses | 自定义基础地址 | 需要 | 支持 | 使用 Responses 协议 |
| **模型翻译** | Anthropic Messages | 自定义基础地址 | 需要 | 支持 | 使用 Messages 协议 |
| **传统翻译** | Google 网页翻译 | 内置固定 | 免 Key | — | 自动识别源语言 |
| **传统翻译** | Google 翻译 API | 内置固定 | 需要 | — | Cloud Translation v2 |

---

## 安装与设置

### 环境要求

- Android 8.0 及以上
- Root 环境，以及支持 **LibXposed API 102** 的 LSPosed
- 上表所列版本的 Discord Android

### 使用步骤

1. **安装并启用**：安装模块 APK，在 LSPosed 中启用模块，作用域勾选 `com.discord`。
2. **配置翻译服务**：打开模块设置页，选择 **模型翻译**（填写基础地址、密钥和模型）或 **传统翻译**（如免 Key 的 Google 网页翻译），并选择目标语言（默认简体中文）。
3. **验证配置**：「检查设置」只检查配置；「测试连接」确认服务能正常响应；「测试翻译」用你提供的文字验证翻译。三项检查都可以在保存前使用。
4. **保存并重启**：保存设置并确认同步成功，然后**强制停止并重启 Discord**。模块尚未激活时也可先保存配置，LSPosed 连接后会自动同步。

<details>
<summary><strong>翻译范围设置（服务器 / 频道规则）</strong></summary>

<br/>

- 在设置页进入「翻译范围」，选择 **默认翻译**（黑名单）或 **默认不翻译**（白名单）。
- 判定顺序为：**频道规则 > 服务器规则 > 默认策略**；删除规则即恢复继承。私信按频道规则与默认策略处理。
- 在 Discord 开发者模式中复制服务器或频道 ID 后手动添加；服务器与频道各最多 **256 条规则**。备注仅用于显示与搜索。
- 编辑完成后先点击 **应用到草稿**，再返回主界面 **保存、同步并重启 Discord**。

</details>

<details>
<summary><strong>开关与日志</strong></summary>

<br/>

- **自动翻译**和模型翻译的**流式请求**默认开启，**项目日志**默认关闭。切换开关后仍需保存并同步。关闭日志不会删除已有记录。
- 更新模块后请强制停止并重启 Discord。论坛功能加载后不支持热重载。

</details>

---

## 隐私与排障

### 隐私

- 待翻译文字会发送给你选择的服务。Discord 已识别的表情、代码、提及和时间戳只传递位置标记；普通文本中的链接、表情和未识别的标记仍可能随请求发送。
- API 密钥保存在本机，仅用于向所配置的服务发起请求；不采集浏览过的服务器或频道列表。
- 诊断日志默认关闭。当前版本不记录消息正文、译文、密钥或服务返回的错误正文。**测试结果和旧版日志可能包含完整错误正文**，分享前请移除敏感信息。

### 常见问题

- **完全不翻译**：确认 LSPosed 作用域包含 Discord、版本受支持、自动翻译已开启、当前频道允许翻译，并在设置页测试服务。短文本、纯链接、纯代码或看起来已是目标语言的内容可能被跳过。
- **出现失败图标**：检查网络连接、超时设置或所选服务是否可用；点击失败图标可手动重试。
- **反馈问题**：请提供 Discord 和模块版本、复现步骤、预期与实际表现。如需附上日志或截图，请先移除敏感信息。

---

<div align="center">

<sub>本项目与 Discord Inc. 无任何关联；Discord 为其注册商标。使用 Xposed/LSPosed 模块可能违反 Discord 服务条款，请自行评估风险。</sub>

<br/>

<sub>MIT License · Copyright (c) 2026 WXM YYDS</sub>

</div>
