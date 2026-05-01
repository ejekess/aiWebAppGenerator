# Blank CodeFather - AI 网页代码生成与可视化编辑平台

> 一句话描述：通过自然语言对话，让 AI 帮你生成网页应用，并支持在实时预览中点选元素进行可视化修改。

## 核心功能

| 功能 | 说明 |
|------|------|
| **AI 对话生成代码** | 输入自然语言描述，AI 自动生成 HTML / 多文件网页 / Vue 项目 |
| **流式响应展示** | AI 思考过程、工具调用、代码输出全部流式展示，体验丝滑 |
| **实时预览** | 生成后立即在右侧预览网页效果 |
| **可视化编辑** | 在预览页面中点选任意元素，直接发送修改指令 |
| **多项目类型支持** | 支持 HTML 单页、多文件网页、Vue 3 完整项目 |
| **自动部署预览** | Vue 项目自动构建，生成可分享的静态部署链接 |

## 技术栈

### 后端
| 技术 | 版本 | 用途 |
|------|------|------|
| Spring Boot | 3.5.11 | Web 框架 |
| Java | 21 | 运行语言 |
| LangChain4j | 1.10.0 | AI 服务编排（兼容任意 OpenAI API 接口） |
| MyBatis-Flex | 1.11.0 | ORM 框架 |
| MySQL | 8.x | 主数据库 |
| Redis | - | 会话缓存、AI 对话记忆 |
| Selenium | 4.35.0 | 封面截图 |
| 腾讯云 COS | - | 静态资源存储 |

### 前端
| 技术 | 版本 | 用途 |
|------|------|------|
| Vue 3 | 3.5.17 | 框架 |
| TypeScript | 5.8 | 类型系统 |
| Vite | 7.x | 构建工具 |
| Ant Design Vue | 4.2.6 | UI 组件库 |
| Pinia | 3.0.3 | 状态管理 |
| Markdown-it + Highlight.js | - | Markdown 渲染与代码高亮 |

## 项目结构

```
blank-codefather/
├── blank-codefather-bakced/          # 后端（Spring Boot）
│   ├── src/main/java/                # Java 源码
│   │   └── com/ljy/blankcodefather/
│   │       ├── ai/                   # AI 服务层
│   │       │   ├── AiCodeGeneratorService.java      # AI 对话服务
│   │       │   ├── AiCodeGeneratorServiceFactory.java # 服务工厂（缓存）
│   │       │   ├── tools/            # AI 工具（文件写入、可视化编辑工具）
│   │       │   ├── model/            # 消息模型、解析器、保存器
│   │       │   └── codeType/         # 代码类型路由
│   │       ├── controller/           # REST API 控制器
│   │       ├── service/              # 业务逻辑层
│   │       │   ├── impl/             # 实现类
│   │       │   │   ├── VisualEditServiceImpl.java      # 可视化编辑编排
│   │       │   │   └── VisualEditWorkspaceService.java # 工作区管理
│   │       │   └── cover/            # 封面部署服务
│   │       ├── config/               # 配置类
│   │       └── model/                # 实体、DTO、枚举
│   ├── src/main/resources/
│   │   ├── application.yml           # 主配置文件（已脱敏）
│   │   ├── mapper/                   # MyBatis XML
│   │   └── prompt/                   # AI 系统提示词
│   └── pom.xml
│
├── blank-codefather-fronted/         # 前端（Vue 3）
│   ├── src/
│   │   ├── app/                      # 核心页面
│   │   │   └── AppChatPage.vue       # 主聊天/预览/编辑页面
│   │   ├── api/                      # API 接口
│   │   ├── components/               # 通用组件
│   │   └── router/                   # 路由配置
│   ├── .env.example                  # 环境变量示例
│   └── package.json
│
└── README.md
```

## 快速开始

### 1. 克隆项目

```bash
git clone https://github.com/ejekess/aiWebAppGenerator.git
cd aiWebAppGenerator
```

### 2. 环境准备

- **Java 21+**
- **Node.js 18+**
- **MySQL 8.x**
- **Redis**
- **npm / pnpm**（前端）

### 3. 数据库初始化

执行 `blank-codefather-bakced/sql/create_table.sql` 创建表结构。

### 4. 配置环境变量

复制后端配置文件中的占位符，替换为你的真实配置：

```bash
# Linux / macOS
export MYSQL_PASSWORD="your_mysql_password"
export LLM_API_KEY="your_llm_api_key"
export COS_SECRET_ID="your_cos_secret_id"
export COS_SECRET_KEY="your_cos_secret_key"

# Windows PowerShell
$env:MYSQL_PASSWORD="your_mysql_password"
$env:LLM_API_KEY="your_llm_api_key"
```

或在 `application.yml` 中直接填写（仅本地开发，不要提交到仓库）。

### 5. 启动后端

```bash
cd blank-codefather-bakced
./mvnw spring-boot:run
# 或 Windows: .\mvnw.cmd spring-boot:run
```

后端默认运行在 `http://localhost:8123/api`

### 6. 启动前端

```bash
cd blank-codefather-fronted
cp .env.example .env.local
# 编辑 .env.local 中的 API 地址（如有需要）
npm install
npm run dev
```

前端默认运行在 `http://localhost:5173`

## 配置说明

### 后端关键配置项

`blank-codefather-bakced/src/main/resources/application.yml`：

| 配置项 | 环境变量 | 说明 |
|--------|----------|------|
| `spring.datasource.password` | `MYSQL_PASSWORD` | MySQL 密码 |
| `langchain4j.open-ai.chat-model.api-key` | `LLM_API_KEY` | 大模型 API Key（支持 OpenAI / 豆包 / DeepSeek 等兼容接口） |
| `langchain4j.open-ai.chat-model.base-url` | `LLM_BASE_URL` | 模型服务地址 |
| `langchain4j.open-ai.chat-model.model-name` | `LLM_MODEL_NAME` | 模型名称 |
| `cos.client.secret-id` | `COS_SECRET_ID` | 腾讯云 COS SecretId |
| `cos.client.secret-key` | `COS_SECRET_KEY` | 腾讯云 COS SecretKey |
| `cos.client.host` | `COS_HOST` | COS 访问域名 |
| `app.screenshot.base-url` | `SCREENSHOT_BASE_URL` | 截图服务预览地址 |

### 前端环境变量

`blank-codefather-fronted/.env.local`：

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `VITE_API_BASE_URL` | `http://localhost:8123/api` | 后端 API 地址 |
| `VITE_APP_PREVIEW_BASE_URL` | `http://localhost:8123/api/static` | 预览资源地址 |
| `VITE_APP_DEPLOY_BASE_URL` | `http://localhost` | 部署预览基础地址 |

## 核心架构

### AI 代码生成流程

```
用户输入 → AiCodeGenTypeRoutingFacade 路由代码类型
    → AiCodeGeneratorService AI 对话（LangChain4j）
    → CodeParser 解析代码块
    → CodeFileSaver 保存文件
    → VueProjectBuilder 构建（Vue 项目）
    → StaticResourceController 提供静态预览
```

### 可视化编辑流程

```
用户点选 iframe 元素 → VisualEditMessageParser 解析协议
    → VisualEditServiceImpl 编排 AI 编辑流程
    → VisualEditTool 工具链（读取/写入/构建/回滚）
    → VisualEditWorkspaceService 工作区管理
    → 自动构建 → 刷新预览
```

### iframe 桥接通信

预览页面通过 `postMessage` 与父页面通信：

| 方向 | 消息类型 | 说明 |
|------|----------|------|
| iframe → 父页面 | `BC_VISUAL_EDIT_BRIDGE_READY` | 桥接就绪 |
| iframe → 父页面 | `BC_VISUAL_ELEMENT_SELECTED` | 用户点选了元素 |
| 父页面 → iframe | `BC_VISUAL_EDIT_MODE` | 通知进入/退出编辑模式 |

桥接脚本由 `StaticResourceController` 在返回 `index.html` 时自动注入。

## 安全设计

- **路径遍历防护**：`normalize() + startsWith()` 双重校验
- **iframe 来源校验**：`event.origin` 严格匹配
- **文件白名单**：可视化编辑只能修改白名单内的文件
- **敏感信息脱敏**：所有密钥、密码使用环境变量或占位符，不提交到仓库

## 许可证

MIT
