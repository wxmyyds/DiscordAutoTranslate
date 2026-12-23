<div align="center">

<img src="app/src/main/res/drawable-nodpi/ic_launcher_art.png" width="96" height="96" alt="Discord AutoTranslate Icon" />

# Discord AutoTranslate

**面向 Discord Android 的原生级 LSPosed 自动翻译模块**<br/>保留 Markdown、代码、提及、投票与论坛排版，在聊天流中无感阅读多语言内容。

<br/>

<p>
  <strong>简体中文</strong>
  &nbsp;&nbsp;|&nbsp;&nbsp;
  <a href="README.en.md"><strong>English</strong></a>
</p>

<p>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest"><img src="https://img.shields.io/github/v/release/wxmyyds/DiscordAutoTranslate?style=for-the-badge&color=5865F2&labelColor=23272A&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/wxmyyds/DiscordAutoTranslate/build.yml?branch=main&style=for-the-badge&color=3BA55D&labelColor=23272A&label=Build" alt="Build Status" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=23272A" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/LibXposed-API%20102-5865F2?style=for-the-badge&labelColor=23272A" alt="LibXposed API 102" />
  <a href="LICENSE"><img src="https://img.shields.io/github/license/wxmyyds/DiscordAutoTranslate?style=for-the-badge&color=ED4245&labelColor=23272A&label=License" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest">下载最新版</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Xposed-Modules-Repo/io.github.wxmyyds.discordautotranslate">LSPosed 模块仓库</a>
  &nbsp;·&nbsp;
  <a href="#支持的-discord-版本">支持版本</a>
  &nbsp;·&nbsp;
  <a href="#快速开始">快速开始</a>
  &nbsp;·&nbsp;
  <a href="#隐私与排障">隐私与排障</a>
</p>

</div>

---

## 核心亮点

<table>
  <tr>
    <td width="50%" valign="top">
      <h4>原生排版完整保留</h4>
      自动保留消息原有的 <strong>Markdown 样式、代码块、链接、表情、提及与时间戳</strong>。若翻译结果结构损坏，将自动拒绝并保留原文显示，不破坏阅读体验。
    </td>
    <td width="50%" valign="top">
      <h4>全场景聊天覆盖</h4>
      覆盖 <strong>消息正文、回复预览、富 Embed、投票卡片及论坛频道</strong>（帖子卡片标题、正文预览与详情页标题），点击图标即可随时在原文与译文间切换。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h4>模型与传统双轨翻译</h4>
      同时支持 <strong>大模型翻译</strong>（OpenAI Compatible / OpenAI Responses / Anthropic Messages，支持流式输出）与 <strong>传统翻译</strong>（免 Key 的 Google 网页翻译 / Google 翻译 API）。
    </td>
    <td width="50%" valign="top">
      <h4>灵活的翻译范围控制</h4>
      支持按服务器与频道设置黑/白名单（频道优先于服务器，各最多 256 条规则）。API 密钥仅保存在本机，不采集浏览记录。
    </td>
  </tr>
</table>

<br/>

## 功能一览

| 场景 | 翻译与交互体验 | 说明 |
| :--- | :--- | :--- |
| **消息正文 & 富 Embed** | 自动判定并翻译，消息编辑后自动重新处理；状态图标实时显示加载、译文、原文与失败状态 | 点击图标切换原文/译文；失败时点击手动重试 |
| **回复预览** | 自动跟随被引用消息的已有译文与显示状态 | 不发起额外重复翻译请求 |
| **投票卡片** | 投票标题图标一键切换整张卡片的原文/译文，保留选项、图片与正常投票操作 | 图片选项仅翻译无障碍描述 |
| **论坛频道** | 帖子卡片支持标题与可见正文预览翻译，右上角按钮切换整卡；详情页标题独立翻译 | 仅匹配已适配的前端资源；范围规则按帖子频道 ID 生效 |

> **暂不支持**：聊天中的帖子链接预览、图片 OCR、语音转写及其他非消息界面文本。若 Discord 推送了尚未适配的新前端更新，论坛功能会自动跳过，不影响普通消息翻译。

<br/>

## 支持的 Discord 版本

请使用下表精确对应的 Discord Android 版本：

| Discord Stable | `versionCode` | 已支持功能 | 安装包 |
| :---: | :---: | :--- | :---: |
| **340.13** | `340013` | 正文、回复预览、富 Embed、投票、论坛 | [OneDrive 下载](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQC_FsEpTW9pQYQTZZX4XrKJAUecfhaG98Q7V0cyTK1MIqg?e=QTqag5) |
| **352.17** | `352017` | 正文、回复预览、富 Embed、投票、论坛 | [OneDrive 下载](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQCbMILHoJWrQYp5eeZrkUTAAT85sbCHsOEhamnOonbWzCg?e=qh9gUL) |

<br/>

## 翻译服务支持

设置页将服务分为 **模型翻译** 与 **传统翻译** 两组，切换分组时自动保留各自已填写的配置与密钥。

| 分组 | 服务 / 协议 | 接口地址 | API 密钥 | 流式请求 | 适用场景 |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **模型翻译** | OpenAI Compatible | 自定义基础地址（自动追加 `/chat/completions`） | 需要 | 支持 | 兼容 OpenAI 及各类中转接口 |
| **模型翻译** | OpenAI Responses | 自定义基础地址（自动追加 `/responses`） | 需要 | 支持 | 适配 OpenAI Responses API |
| **模型翻译** | Anthropic Messages | 自定义基础地址（自动追加 `/messages`） | 需要 | 支持 | 原生对接 Claude 系列模型 |
| **传统翻译** | Google 网页翻译 | 内置固定 | **免 Key** | — | 开箱即用，自动识别源语言 |
| **传统翻译** | Google 翻译 API | 内置固定 | 需要 | — | 官方 Cloud Translation v2 |

<br/>

## 快速开始

### 环境要求

- Android 8.0 及以上
- Root 环境，以及支持 **LibXposed API 102** 的 LSPosed
- 上表所列精确版本的 Discord Android

### 安装与使用

1. **安装并启用**：安装模块 APK，在 LSPosed 中启用模块，作用域勾选 `com.discord`。
2. **配置翻译服务**：打开模块设置页，选择 **模型翻译**（填写基础地址如 `https://api.openai.com/v1`、密钥和模型）或 **传统翻译**（如免 Key 的 Google 网页翻译），并选择目标语言（默认简体中文）。
3. **测试配置**：点击底部的「检查设置」「测试连接」「测试翻译」验证可用性；测试结果支持直接长按复制。
4. **保存并重启**：点击保存并确认同步成功，**强制停止并重启 Discord**。模块尚未激活时也可先保存配置，LSPosed 连接后会自动同步。

<details>
<summary><strong>展开查看：如何设置翻译范围（服务器 / 频道黑白名单）</strong></summary>

<br/>

- 在设置页进入「翻译范围」，选择 **默认翻译**（黑名单模式）或 **默认不翻译**（白名单模式）。
- 优先级为：**频道规则 > 服务器规则 > 默认策略**；删除规则即恢复继承。私信按频道规则与默认策略处理。
- 在 Discord 中开启开发者模式，复制服务器或频道 ID 后手动添加（服务器与频道各最多 **256 条规则**）。备注仅方便自己辨认与搜索。
- 编辑完成后先点击 **应用到草稿**，再回到主界面 **保存、同步并重启 Discord**。

</details>

<details>
<summary><strong>展开查看：开关与日志说明</strong></summary>

<br/>

- **自动翻译**（默认开启）、**流式请求**（默认开启）、**项目日志**（默认关闭）切换后需手动点击保存才会生效。
- 如需排查问题，可临时开启 **项目日志**，保存并重启 Discord 后复现；关闭日志不会删除已有记录。
- 更新模块后建议强制停止并重启 Discord，以确保论坛脚本同步更新。

</details>

<br/>

## 隐私与排障

<table>
  <tr>
    <td width="50%" valign="top">
      <h4>隐私说明</h4>
      <ul>
        <li>仅将需要翻译的消息文本发送到你自行配置的翻译服务；代码、提及、时间戳等仅发送占位标记，URL 与部分表情锚点仍可能随请求发送。</li>
        <li>API 密钥仅保存在本机，不会上传至第三方，也不会采集你浏览过的服务器或频道列表。</li>
        <li>诊断日志默认关闭，且不主动记录消息正文、译文或密钥。<strong>注意</strong>：上游服务返回非 2xx HTTP 错误时，原始错误信息会在测试结果及启用的日志中原样显示，分享截图或日志前请先检查脱敏。</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h4>常见问题</h4>
      <ul>
        <li><strong>完全不翻译</strong>：检查 LSPosed 作用域是否勾选 Discord、Discord 版本是否精确匹配、自动翻译开关与服务配置是否正常。过短文本、纯链接/代码或已是目标语言的内容会被自动跳过。</li>
        <li><strong>出现失败图标</strong>：检查网络连接、超时设置或所选服务是否可用；点击失败图标可手动重试。</li>
        <li><strong>反馈问题</strong>：开启项目日志、保存并重启 Discord 复现后，附上 Discord 版本号、模块版本、复现步骤以及检查过敏感信息的日志。</li>
      </ul>
    </td>
  </tr>
</table>

---

<div align="center">

<sub>本项目与 Discord Inc. 无任何关联；Discord 为其注册商标。使用 Xposed/LSPosed 模块可能违反 Discord 服务条款，请自行评估风险。</sub>

<br/>

<sub>MIT License · Copyright (c) 2026 WXM YYDS</sub>

</div>
