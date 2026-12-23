<div align="center">

<img src="app/src/main/res/drawable-nodpi/ic_launcher_art.png" width="96" height="96" alt="Discord AutoTranslate Icon" />

# Discord AutoTranslate

**A Native-Grade LSPosed Auto-Translation Module for Discord Android**<br/>Read multilingual chats seamlessly with Markdown, code blocks, mentions, polls, and forum layouts intact.

<br/>

<p>
  <a href="README.md"><strong>简体中文</strong></a>
  &nbsp;&nbsp;|&nbsp;&nbsp;
  <strong>English</strong>
</p>

<p>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest"><img src="https://img.shields.io/github/v/release/wxmyyds/DiscordAutoTranslate?style=for-the-badge&color=5865F2&labelColor=23272A&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/wxmyyds/DiscordAutoTranslate/build.yml?branch=main&style=for-the-badge&color=3BA55D&labelColor=23272A&label=Build" alt="Build Status" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=23272A" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/LibXposed-API%20102-5865F2?style=for-the-badge&labelColor=23272A" alt="LibXposed API 102" />
  <a href="LICENSE"><img src="https://img.shields.io/github/license/wxmyyds/DiscordAutoTranslate?style=for-the-badge&color=ED4245&labelColor=23272A&label=License" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest">Latest Release</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Xposed-Modules-Repo/io.github.wxmyyds.discordautotranslate">LSPosed Repo</a>
  &nbsp;·&nbsp;
  <a href="#supported-discord-versions">Supported Versions</a>
  &nbsp;·&nbsp;
  <a href="#quick-start">Quick Start</a>
  &nbsp;·&nbsp;
  <a href="#privacy--troubleshooting">Privacy &amp; FAQ</a>
</p>

</div>

---

## Highlights

<table>
  <tr>
    <td width="50%" valign="top">
      <h4>Native Formatting Preserved</h4>
      Keeps original <strong>Markdown styles, code blocks, links, emojis, mentions, and timestamps</strong> intact. Corrupted or malformed translations are automatically rejected so the original message stays readable.
    </td>
    <td width="50%" valign="top">
      <h4>Full Chat Surface Coverage</h4>
      Covers <strong>messages, reply previews, rich embeds, poll cards, and forum channels</strong> (post card titles, visible body previews, and thread detail titles). Tap the inline icon anytime to toggle original and translated text.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h4>LLM &amp; Traditional Engines</h4>
      Supports both <strong>Model Translation</strong> (OpenAI Compatible / OpenAI Responses / Anthropic Messages with streaming) and <strong>Traditional Translation</strong> (keyless Google Web Translate / Google Cloud Translation API).
    </td>
    <td width="50%" valign="top">
      <h4>Flexible Scope Controls</h4>
      Configure allowlist or denylist defaults with up to 256 server rules and 256 channel rules (channel overrides server). API keys stay strictly on-device, and browsing history is never collected.
    </td>
  </tr>
</table>

<br/>

## Feature Overview

| Surface | Experience &amp; Interaction | Notes |
| :--- | :--- | :--- |
| **Messages &amp; Rich Embeds** | Auto-detects and translates; re-evaluates after message edits; inline icon shows loading, translated, original, and error states | Tap to toggle original/translation; tap error icon to retry manually |
| **Reply Previews** | Automatically mirrors the referenced message's translation and toggle state | Never sends duplicate translation requests |
| **Poll Cards** | Poll title icon toggles the entire card between original and translated text while keeping options, images, and voting intact | Image choices translate accessibility descriptions only |
| **Forum Channels** | Translates post card titles and visible body previews (top-right button toggles the card); thread detail titles translate independently | Matches verified frontend bundles only; scope rules use the thread channel ID |

> **Not Supported Yet**: In-chat thread link previews, image OCR, voice transcription, and other non-message UI strings. If Discord delivers an unverified frontend update, forum translation is skipped safely without affecting regular messages.

<br/>

## Supported Discord Versions

Please install one of the exact Discord Android builds listed below:

| Discord Stable | `versionCode` | Supported Surfaces | Discord APK |
| :---: | :---: | :--- | :---: |
| **340.13** | `340013` | Messages, Replies, Embeds, Polls, Forums | [OneDrive](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQC_FsEpTW9pQYQTZZX4XrKJAUecfhaG98Q7V0cyTK1MIqg?e=QTqag5) |
| **352.17** | `352017` | Messages, Replies, Embeds, Polls, Forums | [OneDrive](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQCbMILHoJWrQYp5eeZrkUTAAT85sbCHsOEhamnOonbWzCg?e=qh9gUL) |

<br/>

## Translation Providers

Providers are grouped into **Model Translation** and **Traditional Translation** in Settings, keeping each group's configuration and API key separate when switching.

| Group | Provider / Protocol | Endpoint | API Key | Streaming | Best For |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **Model** | OpenAI Compatible | Custom base URL (`+ /chat/completions`) | Required | Supported | OpenAI and OpenAI-compatible relays |
| **Model** | OpenAI Responses | Custom base URL (`+ /responses`) | Required | Supported | OpenAI's Responses API |
| **Model** | Anthropic Messages | Custom base URL (`+ /messages`) | Required | Supported | Native Claude integration |
| **Traditional** | Google Web Translate | Built-in fixed | **Not Required** | — | Zero-config, auto language detection |
| **Traditional** | Google Translate API | Built-in fixed | Required | — | Official Cloud Translation v2 |

<br/>

## Quick Start

### Requirements

- Android 8.0 or newer
- Root access with an LSPosed build supporting **LibXposed API 102**
- One of the exact Discord Android versions listed above

### Setup Steps

1. **Install &amp; Enable**: Install the module APK, enable it in LSPosed, and check `com.discord` in its scope.
2. **Choose a Provider**: Open the module settings, pick **Model Translation** (base URL such as `https://api.openai.com/v1`, API key, and model) or **Traditional Translation** (such as keyless Google Web Translate), and select your target language (defaults to Simplified Chinese).
3. **Test Your Setup**: Use **Check Settings**, **Test Connection**, and **Test Translation** at the bottom of the screen. Test results can be selected and copied directly.
4. **Save &amp; Restart**: Save settings, confirm sync succeeded, then **force-stop and restart Discord**. If the module is not yet active, settings are saved locally and synced automatically once LSPosed connects.

<details>
<summary><strong>Expand: Setting Up Translation Scope (Server &amp; Channel Rules)</strong></summary>

<br/>

- Open **Translation Scope** and pick **Translate by default** (denylist mode) or **Do not translate by default** (allowlist mode).
- Precedence: **Channel Rule &gt; Server Rule &gt; Default Policy**. Deleting a rule restores inheritance. Direct messages follow channel rules and the default policy.
- Enable Developer Mode in Discord, copy the server or channel ID, and add it manually (up to **256 rules** each for servers and channels). Notes are for display and search only.
- Tap **Apply to Draft**, then return to the main screen to **Save, sync, and restart Discord**.

</details>

<details>
<summary><strong>Expand: Toggles &amp; Project Logging</strong></summary>

<br/>

- **Auto Translate** (on by default), **Streaming** (on by default), and **Project Logging** (off by default) take effect only after you tap Save.
- For troubleshooting, temporarily enable **Project Logging**, save, and restart Discord to reproduce. Turning logging off does not erase existing logs.
- After updating the module, force-stop and restart Discord so forum scripts reload cleanly.

</details>

<br/>

## Privacy &amp; Troubleshooting

<table>
  <tr>
    <td width="50%" valign="top">
      <h4>Privacy</h4>
      <ul>
        <li>Only translatable message text is sent to the provider you configure. Code blocks, mentions, and timestamps are replaced with placeholders; URLs and certain emoji anchors may still be sent.</li>
        <li>API keys are stored locally on your device only. Visited servers and channels are never collected.</li>
        <li>Diagnostic logging is off by default and never logs message bodies, translations, or credentials. <strong>Note</strong>: raw non-2xx upstream HTTP error bodies appear in test results and enabled logs—check and redact before sharing.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h4>Troubleshooting</h4>
      <ul>
        <li><strong>Nothing translates</strong>: Verify LSPosed scope, exact Discord version, Auto Translate toggle, and provider settings. Very short text, pure links/code, or text already in the target language is skipped automatically.</li>
        <li><strong>Error icon shown</strong>: Check network connectivity, timeout, or provider availability; tap the error icon to retry manually.</li>
        <li><strong>Reporting issues</strong>: Enable Project Logging, save, and restart Discord to reproduce, then include your Discord version, module version, reproduction steps, and redacted logs.</li>
      </ul>
    </td>
  </tr>
</table>

---

<div align="center">

<sub>This project is not affiliated with Discord Inc.; Discord is a registered trademark of Discord Inc. Using Xposed/LSPosed modules may violate Discord's Terms of Service—use at your own discretion.</sub>

<br/>

<sub>MIT License · Copyright (c) 2026 WXM YYDS</sub>

</div>
