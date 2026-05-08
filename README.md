# Blank CodeFather

Blank CodeFather 是一个 AI 网页代码生成与可视化编辑平台。用户通过自然语言描述需求，系统生成 HTML、多文件网页或 Vue 项目，并支持在实时预览中点选页面元素进行二次编辑。

## 核心能力

| 功能 | 说明 |
| --- | --- |
| AI 对话生成 | 通过自然语言生成 HTML / 多文件网页 / Vue 项目 |
| 流式输出 | 使用 `POST /app/chat/stream` + NDJSON 保留打字机效果 |
| 结构化对话历史 | 使用 `conversation_turn` 存储 `ContentBlock[]`、摘要文本和模型回放数据 |
| 实时预览 | 生成代码后通过 iframe 预览页面效果 |
| 可视化编辑 | 在 iframe 中点选元素，前端提交结构化上下文，AI 调用工具修改文件 |
| 静态部署 | 将生成代码部署到本地静态目录，并返回可访问链接 |
| 封面生成 | 部署后异步截图并上传 COS，回填应用封面 |

## 技术栈

### 后端

| 技术 | 用途 |
| --- | --- |
| Java 21 | 后端运行环境 |
| Spring Boot 3 | Web 框架 |
| LangChain4j 1.10.0 | AI 服务编排、流式响应、工具调用、ChatMemory |
| MyBatis-Flex | ORM |
| MySQL | 应用、用户、对话历史存储 |
| Redis | LangChain4j ChatMemory 缓存 |
| Selenium | 部署封面截图 |
| 腾讯云 COS | 封面图片存储 |

### 前端

| 技术 | 用途 |
| --- | --- |
| Vue 3 | 前端框架 |
| TypeScript | 类型系统 |
| Vite | 开发和构建 |
| Ant Design Vue | UI 组件 |
| Pinia | 全局状态 |
| Markdown-it / Highlight.js | AI 回复渲染和代码高亮 |

## 项目结构

```text
blank-codefather/
├── blank-codefather-bakced/          # Spring Boot 后端
│   ├── src/main/java/com/ljy/blankcodefather/
│   │   ├── ai/                       # LangChain4j 服务、工具、代码生成
│   │   ├── controller/               # REST / NDJSON 流式接口
│   │   ├── service/                  # 应用、对话、可视化编辑、部署业务
│   │   ├── model/                    # Entity / DTO / VO
│   │   ├── config/                   # 模型、Redis、COS、MVC 配置
│   │   └── utils/                    # Prompt 和通用工具
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   ├── application-local.yml
│   │   └── prompt/
│   ├── sql/create_table.sql
│   └── README.md                     # 后端详细架构文档
│
├── blank-codefather-fronted/         # Vue 3 前端
│   ├── src/
│   │   ├── app/AppChatPage.vue       # 对话、预览、可视化编辑主页面
│   │   ├── api/                      # 后端接口封装
│   │   ├── admin/                    # 管理端页面
│   │   ├── components/
│   │   ├── router/
│   │   └── stores/
│   └── README.md
│
└── README.md                         # 项目总览
```

## 当前数据流

```mermaid
flowchart LR
  User["用户"] --> FE["Vue 前端"]
  FE --> AppApi["/app"]
  FE --> ConvApi["/conversationTurn"]
  AppApi --> AppService["AppServiceImpl"]
  AppService --> AI["LangChain4j AiService"]
  AI --> Tools["FileWriteTool / VisualEditTool"]
  AppService --> Assembler["ConversationAssembler"]
  Assembler --> ConvDB[("conversation_turn")]
  AppService --> AppDB[("app")]
  AI --> CodeDir["tmp/code_output"]
  AppService --> DeployDir["tmp/code_deploy"]
  DeployDir --> Static["/static/{deployKey}/**"]
  Static --> FE
  AI --> Redis[("Redis chat:memory:{appId}")]
```

关键边界：

- `conversation_turn.content_json` 是前端历史展示的事实源。
- `conversation_turn.plain_text` 用于列表、搜索和摘要。
- `conversation_turn.replay_json` 用于模型多轮回放。
- 生成代码不存数据库，写入 `tmp/code_output/`。
- 部署后的静态资源来自 `tmp/code_deploy/{deployKey}`。

## 统一对话协议

旧协议已经废弃：

- `GET /app/chat/gen/code`
- EventSource / SSE 事件流
- `[BC_VISUAL_EDIT]...[/BC_VISUAL_EDIT]` 字符串协议
- `chat_history.message`

当前统一接口：

```http
POST /app/chat/stream
Content-Type: application/json
Accept: application/x-ndjson
```

请求示例：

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

流式返回是 NDJSON，每一行一个 frame：

```json
{"type":"start","turnId":"...","role":"assistant","mode":"chat"}
{"type":"block","turnId":"...","index":0,"block":{"type":"text","text":""}}
{"type":"delta","turnId":"...","index":0,"text":"正在生成"}
{"type":"done","turnId":"..."}
```

`delta` 只追加到 `text` / `thinking` block，用于打字机效果。工具调用、工具结果和可视化编辑结果使用完整 `block` 返回。

## 可视化编辑

可视化编辑仍保留 iframe `postMessage` 桥接，但聊天内容不再拼接字符串协议。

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
  BE->>AI: Prompt + visual context
  AI->>Tool: tool call
  Tool->>FS: update files
  BE-->>FE: NDJSON thinking/tool/text/result frames
```

保留的 iframe bridge 事件：

- `BC_VISUAL_EDIT_BRIDGE_READY`
- `BC_VISUAL_EDIT_MODE`
- `BC_VISUAL_ELEMENT_SELECTED`

## Thinking 模型说明

流式生成和可视化编辑统一使用后端的 `reasoningStreamingChatModel` 配置。

`application-local.yml` 中需要关注：

```yaml
langchain4j:
  open-ai:
    streaming-chat-model:
      model-name: ...
      return-thinking: true
      send-thinking: true
      thinking-field-name: reasoning_content
```

说明：

- `return-thinking`：接收供应商返回的推理内容。
- `send-thinking`：后续请求把历史 thinking 重新发回供应商。
- `thinking-field-name`：OpenAI 兼容供应商的推理字段名，DeepSeek 类接口通常是 `reasoning_content`。

如果出现：

```text
The `reasoning_content` in the thinking mode must be passed back to the API.
```

优先处理：

1. 确认 `send-thinking: true`。
2. 清理 Redis：`chat:memory:{appId}`。
3. 重启后端，清掉 Caffeine 中旧的 `AiService` 实例。
4. 确认历史中没有缺少 thinking 的脏 assistant replay。

## 快速启动

### 环境要求

- Java 21+
- Node.js 18+
- MySQL 8+
- Redis
- npm / pnpm

### 初始化数据库

执行：

```bash
cd blank-codefather-bakced
mysql -u root -p < sql/create_table.sql
```

### 启动后端

```bash
cd blank-codefather-bakced
./mvnw spring-boot:run
```

Windows：

```powershell
cd blank-codefather-bakced
.\mvnw.cmd spring-boot:run
```

默认 API 地址：

```text
http://localhost:8123/api
```

### 启动前端

```bash
cd blank-codefather-fronted
npm install
npm run dev
```

默认前端地址：

```text
http://localhost:5173
```

## 关键接口

| 接口 | 说明 |
| --- | --- |
| `POST /app/add` | 创建应用 |
| `GET /app/get/vo` | 获取应用详情 |
| `POST /app/chat/stream` | 统一聊天 / 生成 / 可视化编辑流式接口 |
| `GET /conversationTurn/app/{appId}` | 获取应用对话历史 |
| `POST /conversationTurn/admin/list/page/vo` | 管理端分页查询对话 |
| `POST /app/deploy` | 部署应用 |
| `GET /app/download/{appId}` | 下载生成代码 |
| `GET /static/{deployKey}/**` | 访问部署静态资源 |

## 详细文档

- 后端架构和协议细节：`blank-codefather-bakced/README.md`
- 前端项目说明：`blank-codefather-fronted/README.md`

## 开发注意事项

- 不要恢复 `chat_history` 运行时链路，当前主表是 `conversation_turn`。
- 不要把可视化编辑上下文塞回用户 message 字符串，使用 `context` block。
- 不要从 `plain_text` 构造模型上下文，模型回放只使用 `replay_json`。
- 生成代码文件在本地目录，不在数据库。
- 修改模型配置后，重启后端并清理相关 Redis memory。

## License

MIT

