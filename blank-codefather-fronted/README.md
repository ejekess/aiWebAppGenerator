# blank-codefather-fronted

基于 `Vue 3 + Vite + Ant Design Vue` 的 AI 应用生成平台前端。

## 1. 项目概览

本项目核心能力：

- 主页输入提示词创建应用
- 应用对话页通过 SSE 流式生成代码并实时展示
- 应用编辑页支持权限化编辑（无权限可只读）
- 管理端支持应用/用户管理与精选应用维护

## 2. 技术栈

- 框架：`Vue 3`（Composition API + `<script setup>`）
- 路由：`vue-router`
- 状态：`pinia`
- UI：`ant-design-vue`
- 请求：`axios`
- 构建：`vite`

## 3. 本地启动

```bash
npm install
npm run dev
```

常用命令：

```bash
npm run build
npm run preview
npm run type-check
npm run lint
npm run format
```

## 4. 环境变量

参考 [.env.example](/d:/javapro/blank-codefather/blank-codefather-fronted/.env.example)：

- `VITE_API_BASE_URL`：后端 API 基础地址
- `VITE_APP_PREVIEW_BASE_URL`：应用生成预览地址
- `VITE_APP_DEPLOY_BASE_URL`：应用部署访问地址

统一读取位置：  
[runtimeEnv.ts](/d:/javapro/blank-codefather/blank-codefather-fronted/src/config/runtimeEnv.ts)

## 5. 目录结构（核心）

```text
src/
  access/               # 路由鉴权
  admin/                # 管理页
  api/                  # OpenAPI 生成接口
  app/                  # 应用聊天/编辑页
  components/
    app/                # 复用应用组件（卡片、详情弹窗）
  config/               # 运行时环境变量
  constants/            # 常量定义（应用类型、默认头像等）
  layouts/              # 页面布局
  router/               # 路由配置
  stores/               # Pinia store
  views/                # 主页/基础页面
```

## 6. 路由调用关系

路由定义文件：  
[index.ts](/d:/javapro/blank-codefather/blank-codefather-fronted/src/router/index.ts)

### 6.1 路由清单

- `/` -> `HomeView`
- `/about` -> `AboutView`
- `/user/login` -> `UserLoginPage`
- `/user/register` -> `UserRegisterPage`
- `/noAuth` -> `NoAuthPage`
- `/app/chat/:id` -> `AppChatPage`（需登录）
- `/app/edit/:id` -> `AppEditPage`（需登录）
- `/admin/appManage` -> `AppManagePage`（管理员）
- `/admin/userManage` -> `UserManagePage`（管理员）

### 6.2 路由鉴权链路

1. `main.ts` 引入 `@/access`  
2. `access/index.ts` 注册 `router.beforeEach`  
3. 根据 `to.meta.access` + `checkAccess` 决定放行/跳转登录/无权限页

## 7. 组件调用关系

### 7.1 顶层装配

1. [main.ts](/d:/javapro/blank-codefather/blank-codefather-fronted/src/main.ts)  
2. [App.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/App.vue)  
3. [BasicLayout.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/layouts/BasicLayout.vue)
4. `BasicLayout` 内部：
   - [GlobalHeader.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/components/GlobalHeader.vue)
   - `RouterView`（页面）
   - [GlobalFooter.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/components/GlobalFooter.vue)

### 7.2 关键页面复用组件

- [HomeView.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/views/HomeView.vue)
  - [AppCardItem.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/components/app/AppCardItem.vue)
- [AppChatPage.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/app/AppChatPage.vue)
  - [AppDetailPopover.vue](/d:/javapro/blank-codefather/blank-codefather-fronted/src/components/app/AppDetailPopover.vue)

## 8. 页面与 API 对应

接口定义文件：  
[appController.ts](/d:/javapro/blank-codefather/blank-codefather-fronted/src/api/appController.ts)

- HomeView
  - `addApp`
  - `listMyAppByPage`
  - `listGoodAppByPage`
- AppChatPage
  - `getMyAppById`
  - `deployApp`
  - `GET /app/chat/gen/code`（SSE）
  - `deleteMyApp` / `adminDeleteApp`
- AppEditPage
  - `getMyAppById` / `adminGetAppById`
  - `updateApp` / `adminUpdateApp`
- AppManagePage
  - `adminListAppByPage`
  - `adminUpdateApp`
  - `adminDeleteApp`

## 9. 常量与全局约定

- 应用相关常量：  
  [appMeta.ts](/d:/javapro/blank-codefather/blank-codefather-fronted/src/constants/appMeta.ts)
  - `codeGenType`：`html` / `multi-file`
  - `priority`：`0`（普通应用）/ `99`（精品应用）
  - 默认应用封面：`APP_DEFAULT_COVER`
- 用户相关常量：  
  [userMeta.ts](/d:/javapro/blank-codefather/blank-codefather-fronted/src/constants/userMeta.ts)
  - 默认用户头像：`USER_DEFAULT_AVATAR`

## 10. 维护建议

- 新增页面先在 `router/index.ts` 补路由与 `meta.access`
- 通用业务规则优先放 `constants/`，避免魔法值散落
- 可复用 UI 优先放 `components/app/` 等目录
- 每次改动同步更新本 README 的“项目概览/调用关系/API 映射”

