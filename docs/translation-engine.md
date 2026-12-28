# 检测、翻译协议与配置

## 自然语言检测

`EnglishDetector` 消费同次捕获的输入：去除精确 `<xN>` 标签、以空格屏蔽 `<keepN/>`，再过滤 URL、反引号代码及自定义 emoji。必须有可提取 TEXT、至少 4 个 Unicode 字母，字母占非空白字符至少 0.5。不因存在代码块或 opaque/TEXT 节点数量比例否决混合正文。

目标文字体系命中阈值为字母的 0.2；中文目标还要求没有假名/韩文音节，日文目标遇假名即跳过。拉丁字母语言等共享文字体系无法可靠区分，纯汉字日文、短文和混合语言也存在误判。此处是脚本筛选，不是完整语言识别模型。

宿主已解析的 Annotated 代码、提及、时间戳等节点仅提供位置标记，不读取内部内容。纯保留节点没有自然语言，不触发翻译；Primitive 沿用已有反引号过滤，不保证识别所有原始 Markdown 代码形式。

## 协议与网络

| `provider_protocol` | 基础地址后追加端点 | 响应方式 |
|---|---|---|
| `openai-compatible`（默认） | `/chat/completions` | JSON `choices.0.message.content` 或 SSE delta |
| `openai-responses` | `/responses` | JSON message/output_text 或 SSE response.output_text.delta |
| `anthropic-messages` | `/messages` | JSON text 块或 SSE；请求 `max_tokens=8192` |
| `google-web` | 内置 `translate.googleapis.com/translate_a/single` | 免 Key 表单 POST，`client=dict-chrome-ex`、`sl=auto`、`dt=t&dt=rm`；返回 JSON 数组 |
| `google-api` | 内置 `translation.googleapis.com/language/translate/v2` | API Key JSON POST，返回 `data.translations` |

请求按所选协议构造，使用系统 `org.json` 和 `HttpURLConnection`。配置校验解析一次额外请求头，实际请求复用并追加协议认证头。默认提示词按目标语言生成；自定义提示词不随目标语言改写。协议层去除提示词首尾空白后，统一附加行段及保留标记规则。

原生结构统一用扁平的 `<xN>…</xN>` 范围和 `<keepN/>` 保留叶锚点。模型协议和 `google-api`（`format=text`）直接使用这套语法；模型仍按原提示词优先保持位置。

只有 `google-web` 在表单编码前把范围改写为 `<span id="N"> … </span>`、把保留叶及 URL 锚点改写为 `<span k="N"></span>`，URL 编号独立于内部编号。实测在带样式的重复数字短语后另起一行放 URL 时，网页端会丢失旧斜体标签的结束标记。现在按 `id` 和 `k` 区分非空范围与空锚点，不接受旧标签，也不能用锚点的结束标签关闭样式。

整条输入只发一个 `q`，不逐槽请求。网页端样式内容两侧各加一个普通空格；拼接所有响应片段后才解析标签，每侧至多去掉一个标签内填充空格，不修改外部文本。`WebRequest` 只在原文样式与保留标记以外的普通区间按位置提取 URL，表单和解码器共用同一次捕获。范围内的文件名等文字不会生成嵌套锚点。解码时按出现顺序核对 URL 编号并恢复原值，缺失、重复、未知或乱序均在缓存前拒绝；即使原文 URL 值相同，或者论坛、投票等纯文本不经过节点回填，也执行相同校验。不使用 `<kN/>` 别名，也不把上游直接返回的内部标记当成网页标签。原文与网页标记命名空间冲突时拒绝该请求。

`google-web` 解码时，只有发现原文列为非空白字符串、译文列为 `null`、空串或纯空白的片段，才在项目日志中按响应汇总这三类数量（`google.web.blankTranslationPairs`）。不计无原文的注音元数据，不补译文或分隔符。该计数不是回填区间计数，不能用日志时间将并发响应与某次拒绝对应。

`TranslationMarkers` 只接受完整、非空、无嵌套的范围。`0 < x < 10` 等普通比较式不占用标记命名空间。解开相邻样式后还要检查拼出的保留前缀，遇到真实保留叶即结束当前检查区间，不跨节点拼接。实际翻译和翻译测试还由 `Segments` 比对源文：保留叶数量、值、顺序必须一致；样式编号不得缺失、重复、新增或跨保留叶。样式范围内不得插入保留叶。网页标签畸形或内部标记校验失败不修复、不改走其他翻译源。原生父节点、行、列表项和 URL/emoji 边界另由[回填计划](rendering.md)核对。

每次请求只创建一个协议 decoder，不切换解析模式。`SseReader` 以空行提交完整事件，支持多行 data、event、注释和 CR/LF/CRLF。Compatible 必须收到 `[DONE]`，Responses 必须收到 `response.completed`，Anthropic 必须收到 `message_stop`；结束后不等待 EOF。缺结束事件、已识别的错误帧、异常停止原因、所读取文本字段类型错误会失败，不返回该请求已收集的部分译文。这些检查不构成完整响应 schema 校验。包装标签回显属于 `Segments` 译文防损坏校验：实际翻译及翻译测试拒绝，连接测试不执行该内容校验。

非流式 Chat 必须显式返回 `finish_reason:"stop"`，并拒绝非 null 的 `message.refusal`、`tool_calls` 和 `function_call`；Anthropic 必须返回字符串 `stop_reason:"end_turn"` 或 `"stop_sequence"`，只拼接 text 内容块，跳过非对象及非 text 项。

Chat 与 Anthropic SSE 必须收到各自结束事件，但不强制出现停止原因；原因缺失、null 或空字符串时不检查取值，非空时与 JSON 共用正常停止原因校验。Chat SSE 只提取 `delta.content`，当前不检查 `delta.refusal`、`tool_calls` 或 `function_call`，不能把结束事件当作这些字段均已校验的证明。

Responses 按 `output_index`、`content_index` 和 `item_id` 收集文本增量，校验递增事件序号，并逐段核对完成响应；按 output/content 顺序拼接全部 `message/output_text`，跳过 reasoning、工具等非 message output 项，拒绝 message 内容中的 refusal、流式 refusal 事件、failed、incomplete 和完成文本不一致。流式和非流式共用同一个完成文本提取操作，不用 `.done` 快照重复追加或补齐缺失增量。事件格式参见 [OpenAI 流式响应文档](https://developers.openai.com/api/docs/guides/streaming-responses)。

HTTP 累计响应最多 1 MiB 字节，decoder/SSE 累计最多 1 MiB UTF-16 单位，UTF-8 严格校验，禁止跟随重定向。`Http` 共享独立的 `CookieStore`（不触碰全局 `CookieHandler`）：请求按域名/路径/Secure 规则自动附加匹配的 `Cookie`（不覆盖显式传入的 `Cookie` 头），响应收到 `Set-Cookie` 后自动更新内存并将带有效期的持久化 Cookie 原子写入本进程私有目录 `filesDir/dat_cookies.json`（宿主与设置页各自独立）。非 2xx 读取有界 body 后作为 `HTTP <状态码>` 失败；正文保留给设置页测试结果，并在项目日志启用时原样记录。引擎在配置校验和构造请求体前登记 `Http.Request`，取消与连接 attach 原子协调，finally 才释放；实际 worker 是否退出由生命周期另行确认。

## 调度、缓存与错误

等待队列、状态仓库、译文缓存各有独立的 512 上限。并发实际限制为 1–8，默认 4；满队列明确失败。请求和交付都核对任务所有权，旧结果不得覆盖新消息/编辑版本。失败后只有用户点击才重新请求，无自动重试。

缓存键含输入及影响结果的配置版本；API URL、模型、目标语言、协议、流式、系统提示词、凭据指纹变化使旧结果失效。日志开关不影响请求版本、缓存或任务状态。密钥及额外请求头仅以 SHA-256 指纹参与版本编码，不以原值进入指纹字段。

失败只保留原始错误消息，不分类、不翻译、不改写；消息缺失或空白时回退到异常类名，取消为固定消息“任务已取消”。非 2xx 上游响应正文原样附加展示；其他失败不携带响应正文。请求校验失败不缓存；原生重建拒绝时删除对应缓存、标记失败并保留宿主原树。

## 设置与持久化

| 键 | 默认值 | 含义 |
|---|---|---|
| `auto_translate_enabled` | true | 自动翻译开关 |
| `logging_enabled` | false | 项目日志开关，不参与翻译版本 |
| `translation_scope` | 默认翻译、无规则 | 单一 JSON 对象：`defaultTranslate`、`servers`、`channels`；规则含字符串 `id/label` 和布尔 `translate` |
| `api_url` | `https://api.openai.com/v1` | 基础地址，自动追加协议端点 |
| `api_key` / `extra_headers` | 空 | 密钥及每行 `Name: Value` 的额外头 |
| `api_model` | `gpt-4o-mini` | 模型 |
| `target_lang` | `简体中文` | 目标语言；旧列表外值继续保留 |
| `provider_protocol` | `openai-compatible` | 上表协议之一；`google-web` 不需要 API 密钥，`google-api` 使用独立 API 密钥 |
| `streaming_enabled` | true | 模型翻译三种协议共用的流式请求开关，传统翻译协议不使用 |
| `system_prompt` | `Config.DEF_SYSTEM_PROMPT` | 规则式翻译提示词 |
| `timeout_ms` | 30000 | 正整数；HTTP 实际至少 1000 ms |
| `max_concurrency` | 4 | 正整数；调度器实际限制为 1–8 |

缺省键才使用默认值。显式错误类型、未知协议、必填空白或非正整数使快照无效；空密钥和空额外请求头有效。错误快照不能回填成可保存默认表单，只有用户确认重置才能删除已保存配置。

`ConfigurationSync` 是保存、重置、导入和导出的唯一策略。先持久化模块私有 SharedPreferences；本地尚未初始化时从 remote 导入，确认初始化后向 remote 导出。初始化标记随成功事务提交。`PreferenceCommit` 保存失败恢复原键快照并仍报告失败；恢复持久化也失败时本进程阻止读取/同步，直到显式重试成功，不自动更换权威来源。

设置页在既有持久化 executor 上读取和提交配置；包含 poison 检查的权威快照读取也在后台完成，页面重建不会在主线程等待另一个页面的提交锁。`SettingsPersistence` 统一处理读取及停止期间的延后交付；首次读取完成前禁用配置操作。页面弱订阅进程级服务连接，仅未保存草稿写入实例状态，异步完成不得覆盖已恢复草稿或后续编辑。Discord 不监听 remote preferences 变化，**保存并成功同步后重启 Discord 生效**。自动翻译、项目日志与流式请求统一使用原生 Switch；名称和描述反映当前草稿的开启/关闭状态，加载中或配置无效时显示对应状态，不将不可用占位值描述为已关闭。切换仅修改草稿，仍走原有保存/同步链；流式说明区分 SSE 与非流式 JSON，完整校验后才显示译文。

### 翻译范围

`TranslationScope` 是唯一规则模型：频道规则 > 服务器规则 > 默认策略。服务器/频道各最多 256 条规则；ID 只接受无前导零的正十进制 uint64，备注最多 80 UTF-16 单元且只用于显示。重复 ID、未知 JSON 键或错误类型使整份配置无效，不自动修复。未保存新键才默认全部翻译。

原生 `message.bind` 按 profile 捕获 `Message` 的频道 long 和可空 `GuildId` 包装对象（null 表示私信）。两版本 ID getter 的完整名称与返回类型均核实；`GuildId.toString` 返回十进制 ID。`HookBridge` 记录有界行位置；正文及 Embed/Poll 键均回到包含它的行，位置未知时拒绝请求和译文消费。全局开关继续阻止新请求；范围 gate 位于状态创建和缓存读取之前，重试及异步交付重新核对范围和所有权。匹配策略变化（默认动作、各分区 ID 或对应动作）清理状态、卡片及缓存、使旧代次失效；纯备注或规则顺序变化不影响匹配，保留译文、缓存及在途任务所有权。完整对象相等与序列化仍保留备注和顺序，范围不参与 API 请求版本。

设置页使用独立平铺规则卡片、默认策略及搜索/编辑弹窗，不使用树形三态列表。仅“应用到草稿”交给已有配置保存链；取消不保存，旋转/停止保留编辑器草稿和正在编辑的 ID/备注/动作，远程导入不得覆盖正在编辑的副本。添加规则只接受手动输入 ID；不采集最近目录、不持久化浏览位置、不 hook 真实名称。运行时位置仅保存在有界行映射中，用于统一规则判定。

### 设置页 API 测试与结果

三种测试使用当前表单快照，不要求先保存，也不要求 LSPosed 可用；草稿测试不会提交设置或启用日志；不受消息服务器/频道范围限制。离线检查复用 `JsonApiEngine.validateConfig`；两个网络测试通过唯一的 `ApiTester.newCall(cfg, TestKind, text)` 请求链路运行。固定探针只由 `ApiTester` 选择，设置页传入的测试文本不影响连接测试。页面停止时主动断开其 HTTP 请求并取消 Future，迟到结果不更新页面。

| 测试类型 | 成功的含义 | 结果中的译文 |
|---|---|---|
| `CONFIGURATION`（检查设置） | 离线配置校验通过；未请求网络，不能证明密钥、模型或连接可用 | 无 |
| `CONNECTION`（测试连接） | 固定探针请求成功，按所选协议及 SSE/JSON 模式完成响应解析；**HTTP 200 不够**，不能忽略无效结构、异常停止或缺少完成事件 | 无；不运行译文防损坏校验 |
| `TRANSLATION`（测试翻译） | 测试文本的请求、完整协议解析及 `Segments` 译文防损坏校验通过（非空、包装标签、旧分段标记、样式与保留节点定位、占位符及长度比例）；不证明宿主节点重建的行段、样式或链接投影校验通过 | 仅成功时展示译文；失败不展示部分或损坏结果 |

`ApiTester.Result` 返回测试类型、成功标志、耗时和 `Failure`。设置页由唯一的 `ApiTestResultFormatter` 通过 `getString` 解析本地化资源，区分三种成功概念；失败只显示测试类型、耗时和原始错误消息，存在上游错误正文时原样追加，不显示类别、原因码、本地化建议或异常类型。耗时只用于页面显示，不进入日志。Failure 仅包含 `message / upstreamErrorBody`：`message` 是失败异常的原始消息，取消为“任务已取消”；仅非 2xx HTTP 错误携带未经修改的上游正文，其余失败的 `upstreamErrorBody` 为 null。不携带原异常对象。

## 日志

`ProjectLog` 是本项目的唯一日志出口，默认及无效配置均关闭；启动时先读取已保存开关，再记录日志。关闭时不写输出、不消耗 once 去重键，重新开启可重新记录诊断。关闭日志不改变业务失败处理，也不删除既有日志或控制框架自身日志。

- **设置页进程：logcat**，标签为 `DiscordAutoTranslate`。页面不挂载 LSPosed 框架输出；不需要 LSPosed 连接，也不需要重启页面。必须将“项目日志”开关设为开启并成功保存后生效，或加载/导入已确认本地保存的值；草稿切换、草稿测试和失败的本地提交都不能强行开启日志。保存成功先应用已确认本地快照，再输出保存结果；远程同步失败仍与本地保存成功分开记录。成功保存关闭开关或重置为默认配置后，连该成功结果日志也不输出。
- **Discord 进程：logcat + LSPosed 项目日志**，框架输出仅由模块入口挂载，使用 remote 配置。因此需保存并同步成功后重启 Discord，设置页的 logcat 诊断与 Discord 的 LSPosed 诊断不是同一进程/目的地。
- 网络请求收到非 2xx 状态时，`JsonApiEngine` 将 HTTP 状态和上游响应正文交给统一错误结果；设置页测试结果原样显示正文，`ProjectLog` 在日志开关启用时也原样记录正文。HTTP 200 后的协议/译文错误不把成功响应正文当作错误详情。
- 项目诊断不主动输出原请求正文、译文、消息身份、链接或凭据；**非 2xx 上游错误响应正文是明确允许展示和记录的例外**，不进入缓存或任务状态。错误响应正文可能包含上述敏感内容，分享日志或截图前应检查。
