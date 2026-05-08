# Blank Codefather Backend

Blank Codefather 是一个 AI 网站生成与可视化编辑后端。系统围绕“应用 app + 结构化对话 conversation_turn + 本地代码文件 + 静态部署资源”运行，前端通过流式接口获得打字机效果，后端负责调用 LangChain4j、保存生成代码、维护对话历史、部署静态页面。

## 核心架构

```mermaid
flowchart LR
  FE["Vue 前端"] --> AppApi["/app"]
  FE --> ConvApi["/conversationTurn"]
  AppApi --> AppService["AppServiceImpl"]
  ConvApi --> ConvService["ConversationTurnService"]
  AppService --> AI["LangChain4j AiServices"]
  AI --> Tools["FileWriteTool / VisualEditTool"]
  AppService --> Assembler["ConversationAssembler"]
  Assembler --> ConvService
  ConvService --> DB[("MySQL conversation_turn")]
  AI --> FS["tmp/code_output"]
  AppService --> Deploy["tmp/code_deploy"]
  Deploy --> Static["/static/{deployKey}/**"]
  Static --> FE
  AI --> Redis[("Redis chat:memory:{appId}")]
```

主要模块：

| 模块 | 职责 |
| --- | --- |
| `AppController` / `AppServiceImpl` | 应用管理、聊天生成、部署、下载 |
| `ConversationTurnController` / `ConversationTurnServiceImpl` | 结构化对话历史查询、保存、模型回放 |
| `AiCodeGeneratorServiceFactory` | 按 app 创建 LangChain4j `AiService`，绑定 memory 和工具 |
| `AiCodeGeneratorFacade` | 调用 AI 生成代码，并将 HTML / 多文件代码保存到本地 |
| `ConversationAssembler` | 将 AI token、thinking、tool call、result 统一组装成 NDJSON frame 和 assistant turn |
| `VisualEditServiceImpl` | 可视化编辑链路，调用 `VisualEditTool` 修改项目文件 |
| `StaticResourceController` | 返回部署目录静态资源，并向 HTML 注入可视化编辑 iframe bridge |

## 统一对话协议

旧的 `GET /app/chat/gen/code?message=...`、SSE、`[BC_VISUAL_EDIT]...[/BC_VISUAL_EDIT]`、`chat_history.message` 字符串协议已经废弃。

现在统一使用：

```http
POST /app/chat/stream
Content-Type: application/json
Accept: application/x-ndjson
```

请求体：

```json
{
  "appId": "410383694467371008",
  "mode": "visual_edit",
  "blocks": [
    { "type": "text", "text": "把标题改成红色" },
    {
      "type": "context",
      "kind": "visual_edit_selection",
      "data": {
        "elementTag": "h1",
        "cssSelector": ".hero-title",
        "sourceFilePath": "src/App.vue"
      }
    }
  ]
}
```

`mode` 可选：

| mode | 场景 |
| --- | --- |
| `chat` | 普通生成 / 继续生成 |
| `visual_edit` | iframe 点选元素后的可视化编辑 |

`ContentBlock` 类型：

| type | 用途 |
| --- | --- |
| `text` | 用户文本或 AI 正文 |
| `thinking` | 推理模型返回的思考内容 |
| `tool_call` | AI 即将调用工具 |
| `tool_result` | 工具执行结果 |
| `context` | 可视化编辑上下文，只用于 user turn |
| `result` | 可视化编辑最终结果 |

## 流式返回格式

接口返回 `application/x-ndjson`，每一行是一个 JSON frame：

```json
{"type":"start","turnId":"...","role":"assistant","mode":"chat"}
{"type":"block","turnId":"...","index":0,"block":{"type":"text","text":""}}
{"type":"delta","turnId":"...","index":0,"text":"正在生成"}
{"type":"block","turnId":"...","index":1,"block":{"type":"tool_call","name":"writeFile","argsText":"..."}}
{"type":"done","turnId":"..."}
```

规则：

- `block` 声明一个内容块。
- `delta` 只追加到 `text` / `thinking` block，用于前端打字机效果。
- `tool_call`、`tool_result`、`context`、`result` 是完整 block，不走 token 增量。
- 普通生成和可视化编辑都使用同一套 NDJSON 协议。

## 对话持久化

主表是 `conversation_turn`，不再使用 `chat_history`。

核心字段：

| 字段 | 说明 |
| --- | --- |
| `app_id` | 所属应用 |
| `role` | `user` / `assistant` |
| `mode` | `chat` / `visual_edit` |
| `content_json` | `ContentBlock[]`，前端历史展示的事实源 |
| `plain_text` | 可见文本投影，用于列表、搜索、摘要 |
| `replay_json` | `ReplayTurn`，模型多轮回放使用 |
| `user_id` | 发起用户 |

数据边界：

- 前端历史只读 `content_json`。
- 管理页和搜索使用 `plain_text`。
- LangChain4j memory 只从 `replay_json` 构建。
- 不允许从 `plain_text` 反推模型上下文。

历史查询：

```http
GET /conversationTurn/app/{appId}?pageSize=10&lastCreateTime=...
POST /conversationTurn/admin/list/page/vo
```

## 模型与 Thinking 配置

当前流式生成和可视化编辑统一使用 `reasoningStreamingChatModel`，配置来自：

```yaml
langchain4j:
  open-ai:
    streaming-chat-model:
      base-url: ...
      api-key: ...
      model-name: ...
      max-tokens: 256000
      return-thinking: true
      send-thinking: true
      thinking-field-name: reasoning_content
```

含义：

| 配置 | 说明 |
| --- | --- |
| `return-thinking` | 接收上游返回的 reasoning / thinking 内容 |
| `send-thinking` | 下一轮请求把历史 thinking 发回上游 |
| `thinking-field-name` | OpenAI 兼容供应商使用的字段名，DeepSeek 类接口通常是 `reasoning_content` |

注意：

- 推理模型如果开启 thinking mode，历史 assistant 消息必须能合法回放 reasoning 内容。
- 为避免旧数据或失败记录导致 `reasoning_content must be passed back`，推理模型加载 replay 时会跳过没有 thinking 的 assistant turn。
- 如果修改模型配置后仍报旧错误，优先清理 Redis key：`chat:memory:{appId}`，并重启后端清空 Caffeine 缓存中的旧 AiService 实例。

## 代码生成与文件流向

AI 生成代码不存数据库，而是写入本地文件系统。

```mermaid
flowchart LR
  AI["LLM 输出"] --> Parser["CodeParserExecutor"]
  Parser --> Saver["CodeFileSaverExecutor"]
  Saver --> Output["tmp/code_output/{type}_{appId}"]
  Output --> Preview["前端 iframe 预览"]
  Output --> Deploy["部署复制到 tmp/code_deploy/{deployKey}"]
```

类型：

| codeGenType | 说明 |
| --- | --- |
| `html` | 单 HTML 文件 |
| `multi_file` | HTML / CSS / JS 多文件 |
| `vue_project` | Vue 项目，使用工具写文件并可构建 dist |

## 可视化编辑流向

可视化编辑保留 iframe `postMessage` 桥接事件，但聊天内容不再使用字符串协议。

```mermaid
sequenceDiagram
  participant I as Preview iframe
  participant FE as AppChatPage.vue
  participant BE as VisualEditServiceImpl
  participant AI as LangChain4j AiService
  participant Tool as VisualEditTool
  participant FS as Project files

  I->>FE: BC_VISUAL_ELEMENT_SELECTED
  FE->>BE: POST /app/chat/stream mode=visual_edit blocks[text + context]
  BE->>AI: prompt + structured visual context
  AI->>Tool: edit file tool call
  Tool->>FS: write changed files
  BE-->>FE: NDJSON thinking/tool/text/result frames
```

保留的 iframe bridge 事件：

- `BC_VISUAL_EDIT_BRIDGE_READY`
- `BC_VISUAL_EDIT_MODE`
- `BC_VISUAL_ELEMENT_SELECTED`

这些事件只负责父页面和 iframe 的元素点选通信，不属于聊天内容协议。

## 部署与预览

部署接口：

```http
POST /app/deploy
GET /app/download/{appId}
GET /static/{deployKey}/**
```

目录：

| 目录 | 说明 |
| --- | --- |
| `tmp/code_output/` | AI 生成代码输出目录 |
| `tmp/code_deploy/` | 部署目录，按 `deployKey` 暴露静态资源 |

部署流程：

1. 从 `tmp/code_output/{type}_{appId}` 读取生成代码。
2. Vue 项目优先部署 `dist`，否则部署项目目录。
3. 复制到 `tmp/code_deploy/{deployKey}`。
4. 更新 `app.deployKey` 和 `app.deployedTime`。
5. 异步截图生成封面，上传 COS，回填 `app.cover`。

## Redis Chat Memory

项目使用自定义 `ChatMemoryStore`，基于 `StringRedisTemplate` 存储：

```text
chat:memory:{appId}
```

原因：

- LangChain4j 官方 RedisJSON 方案依赖 `JSON.GET` / `JSON.SET`。
- 标准 Redis 或很多云 Redis 默认没有 RedisJSON 模块。
- 当前实现使用普通 Redis String 保存 `ChatMessage` JSON，避免 RedisJSON 依赖。

排查建议：

- 修改模型 thinking 配置后，清理对应 `chat:memory:{appId}`。
- 修改 `AiCodeGeneratorServiceFactory` 后，重启后端让 Caffeine 缓存失效。

## 常见问题

### `reasoning_content in the thinking mode must be passed back`

原因：

- 当前请求使用推理模型 thinking mode。
- 历史 assistant turn 没有合法的 thinking / reasoning 内容，或未开启 `send-thinking`。

处理：

1. 确认 `application-local.yml` 中：

```yaml
return-thinking: true
send-thinking: true
thinking-field-name: reasoning_content
```

2. 清理 Redis：

```text
chat:memory:{appId}
```

3. 重启后端。

4. 确认新请求日志里 assistant 历史包含 `reasoning_content`。

### 前端没有历史记录

历史从 `conversation_turn.content_json` 查询，不来自 Redis。检查：

- `/conversationTurn/app/{appId}` 是否返回数据。
- `conversation_turn.app_id` 是否正确。
- 当前用户是否是 app 拥有者或管理员。

## ToolExecutionRequest 与 BeforeToolExecution

`ToolExecutionRequest` 是模型发起工具调用的只读数据载体：

| 字段 | 类型 | 作用 |
| --- | --- | --- |
| `id` | `String` | 工具调用唯一 ID |
| `name` | `String` | 工具名称 |
| `arguments` | `String` | 工具参数 JSON 字符串 |

`BeforeToolExecution` 是工具执行前的上下文对象：

| 方法 | 作用 |
| --- | --- |
| `request()` | 获取 `ToolExecutionRequest` |
| `modifyArguments(String newArguments)` | 修改工具参数 |
| `skipExecution(String result)` | 跳过工具执行，直接把结果返回给模型 |

