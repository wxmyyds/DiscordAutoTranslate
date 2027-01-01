# Discord AutoTranslate

<p align="center">An LSPosed translation module for Discord Android<br/>Translations appear directly in the native message UI, keeping Markdown, code, mentions, polls, and forum layouts intact.</p>

<p align="center">
  <a href="README.md"><strong>简体中文</strong></a>
  &nbsp;&nbsp;|&nbsp;&nbsp;
  <strong>English</strong>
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
  <a href="https://github.com/wxmyyds/DiscordAutoTranslate/releases/latest">Latest Release</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Xposed-Modules-Repo/io.github.wxmyyds.discordautotranslate">LSPosed Repo</a>
  &nbsp;·&nbsp;
  <a href="#supported-discord-versions">Supported Versions</a>
  &nbsp;·&nbsp;
  <a href="#install--configure">Install &amp; Configure</a>
  &nbsp;·&nbsp;
  <a href="#privacy--troubleshooting">Privacy &amp; FAQ</a>
</p>

---

## Features

- **Messages & rich embeds**: Translates message bodies and rich embeds, and re-processes edited messages. The icon shows loading, translated, original, and failed states; tap it to toggle original/translated text, or tap the error icon to retry manually.
- **Reply previews**: Reuses the referenced message's existing translation and display state without sending extra requests.
- **Poll cards**: A toggle button next to the poll title switches the whole card between original and translated text while options, images, and voting remain functional; image options translate accessibility descriptions only.
- **Forum channels**: Post cards translate the title and visible body preview, with a top-right button toggling the card; the detail view translates only the title, without translating the opening message twice.
- **Translation providers**: Supports model translation (OpenAI Compatible, OpenAI Responses, Anthropic Messages, with optional streaming) and traditional translation (Google Web Translate, Google Translate API).
- **Translation scope**: Configure translate or do-not-translate rules per server and channel. Channel rules override server rules; unmatched items follow the default policy.
- **Formatting preserved**: Translations must match the original Markdown structure, links, emojis, mentions, and code nodes one-to-one. On mismatch, the replacement is rejected and the original text stays visible.

---

## Supported Discord Versions

The table lists Discord Android versions supported by the current source. Check the [release notes](https://github.com/wxmyyds/DiscordAutoTranslate/releases) for the version you install.

| Discord Stable | `versionCode` | Supported Features | Download |
| :---: | :---: | :--- | :---: |
| **340.13** | `340013` | Messages, Replies, Embeds, Polls, Forums | [OneDrive](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQC_FsEpTW9pQYQTZZX4XrKJAUecfhaG98Q7V0cyTK1MIqg?e=QTqag5) |
| **352.17** | `352017` | Messages, Replies, Embeds, Polls, Forums | [OneDrive](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQCbMILHoJWrQYp5eeZrkUTAAT85sbCHsOEhamnOonbWzCg?e=qh9gUL) |
| **359.24** | `359024` | Messages, Replies, Embeds, Polls, Forums | [OneDrive](https://1drv.ms/u/c/8ccaf25c5b0de4fb/IQBjsobH6SdxQp9HJf9BMkEzAabtMUNNE0zCNjjlWDKcTs8) |

Forum support matches the frontend bundles actually loaded (including verified OTA hot-update bundles). If Discord ships an unverified frontend bundle, forum features are skipped without affecting regular message translation.

---

## Translation Providers

Switching between **Model Translation** and **Traditional Translation** preserves each group's settings. For model translation, enter the provider's base URL without appending an API path. The module does not switch providers on failure.

| Group | Provider | Endpoint | API Key | Streaming | Notes |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **Model** | OpenAI Compatible | Custom base URL | Required | Supported | OpenAI-compatible services |
| **Model** | OpenAI Responses | Custom base URL | Required | Supported | Responses protocol |
| **Model** | Anthropic Messages | Custom base URL | Required | Supported | Messages protocol |
| **Traditional** | Google Web Translate | Built-in fixed | No key | — | Auto source detection |
| **Traditional** | Google Translate API | Built-in fixed | Required | — | Cloud Translation v2 |

---

## Install & Configure

### Requirements

- Android 8.0 or newer
- Root access with an LSPosed build supporting **LibXposed API 102**
- One of the Discord Android versions listed above

### Steps

1. **Install and enable**: Install the module APK, enable it in LSPosed, and check `com.discord` in its scope.
2. **Configure a provider**: Open module settings, choose **Model Translation** (base URL, API key, and model) or **Traditional Translation** (such as keyless Google Web Translate), and select a target language (defaults to Simplified Chinese).
3. **Verify your settings**: **Check settings** validates the configuration offline. **Test connection** checks for a valid response from the provider. **Test translation** translates text you supply. You can run all three checks before saving.
4. **Save and restart**: Save settings and confirm sync succeeded, then **force-stop and restart Discord**. You can also save before the module is active; settings sync automatically once LSPosed connects.

<details>
<summary><strong>Translation scope (server / channel rules)</strong></summary>

<br/>

- Open **Translation scope** and choose **Translate by default** (denylist) or **Do not translate by default** (allowlist).
- Precedence: **Channel rule > Server rule > Default policy**. Deleting a rule restores inheritance. Direct messages follow channel rules and the default policy.
- Enable Developer Mode in Discord, copy the server or channel ID, and add it manually; up to **256 rules** each for servers and channels. Labels are used for display and search only.
- Tap **Apply to draft**, then return to the main screen to **save, sync, and restart Discord**.

</details>

<details>
<summary><strong>Toggles and logging</strong></summary>

<br/>

- **Auto translate** and **Streaming** for model translation are on by default. **Project logs** are off by default. Save and sync any changes. Turning off logs does not delete existing records.
- Force-stop and restart Discord after updating the module. Hot reload is unavailable once forum support has loaded.

</details>

---

## Privacy & Troubleshooting

### Privacy

- Text for translation is sent to the provider you select. Emojis, code, mentions, and timestamps recognized by Discord are represented by placeholders. Links, emojis, and unrecognized markup in plain text may still be sent.
- API keys are stored locally and used only to send requests to the configured provider. Visited server or channel lists are never collected.
- Diagnostic logging is off by default. Current logs omit message bodies, translations, credentials, and provider error bodies. **Test results and logs from older versions may contain full error responses.** Remove sensitive information before sharing.

### Troubleshooting

- **Nothing translates**: Check that LSPosed includes Discord in scope, the Discord version is supported, auto-translate is on, and the current channel allows translation. Test the provider in settings. Short messages, links or code alone, and text that appears to be in the target language may be skipped.
- **Error icon shown**: Check network connectivity, timeout settings, or provider availability; tap the error icon to retry manually.
- **Reporting an issue**: Include the Discord and module versions, steps to reproduce, and expected and actual behavior. Remove sensitive information from any logs or screenshots you share.

---

<div align="center">

<sub>This project is not affiliated with Discord Inc.; Discord is a registered trademark of Discord Inc. Using Xposed/LSPosed modules may violate Discord's Terms of Service—use at your own risk.</sub>

<br/>

<sub>MIT License · Copyright (c) 2026 WXM YYDS</sub>

</div>
