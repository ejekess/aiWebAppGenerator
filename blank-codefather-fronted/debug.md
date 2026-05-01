# 迭代更新日志

## 2026-02-28

### 1. 解决 Long 类型 ID 精度丢失问题

- **背景**：后端采用了 JSON 配置，将 `Long` 类型转化为 `String` 避免大数前端精度丢失。但在 `openapi` 自动从 Swagger 获取的 API 文件中，`id` 依然是 `number` 类型。
- **更新**：
  - 更新了 `src/api/typings.d.ts` 中涉及用户、返回结果类的所有 `id` 字段定义，由 `number` 改为了 `string`。
  - 修改了 `src/api/userController.ts` 里对 `id` 作为路径参数时的传参定义。
  - 更新了 `src/admin/UserManagePage.vue` 中的 `doDelete(id: string)` 方法参数类型。

### 2. 优化应用初始化未登录警告提示

- **背景**：系统初始打开时，因为检查登录态会发起 `/user/get/login`，如果用户未登录，后端抛出 `40100` 错误，导致全局拦截器直接在页面顶部弹出令人不悦的黄色警告 `"请先登录"` 并且强制重定向，非常影响首页体验。
- **更新**：
  - 更新了 `src/stores/loginUser.ts`，为 `fetchLoginUser` 加入 `try-catch` 用于捕获启动报错防止控制台刷红。
  - 在 `src/axios/request.ts` 的响应拦截器里过滤掉了针对 `user/get/login` 路径或在初始阶段页面的 `40100` 页面主动告警触发逻辑。

### 3. 实现并集成无权限默认页

- **背景**：访问没有权限的内容目前只是弹窗拦截但无页面视觉反馈效果。
- **更新**：
  - 增设了基于 Ant Design Vue 构建的 403 页面 `src/views/NoAuthPage.vue` 并且纳入了路由管理 `/noAuth` 。
  - 更新了全局路由权限拦截逻辑 `src/access/index.ts`（即通过 `checkAccess` 检查失败后主动路由至 `/noAuth` 页面）。

### 4. 根据权限动态控制导航栏展示

- **背景**：之前所有路由（登录、管理等）都在菜单暴露，可能导致越权点击。
- **更新**：
  - 重构了 `src/router/index.ts` 暴露 `routes` 配置列表，给不需要出现在菜单里的路由加入了 `meta: { hideInMenu: true }`。
  - 将 `src/components/GlobalHeader.vue` 中的导航栏修改为了动态计算属性。循环 `routes` 时不仅过滤掉 `hideInMenu`，还对每一项使用 `checkAccess(loginUser, needAccess)` 判权匹配，仅当该角色合法时才渲染改项，彻底在头部隐去无权页面。

### 5. 修复用户管理分页查询 API 本体参数报错 (400 Bad Request)

- **背景**：通过 OpenAPI 生成的 `listUserVoByPage` 查询接口被自动映射为了 `GET` 请求搭配 URL 参数形式传递，而后端 Spring Boot `@RequestBody` 其实严格要求该方法为 `POST` 请求且必须在 JSON Body 中传递 `UserQueryRequest`。这导致了点击管理员前端用户管理页面时，因为请求体丢失抛出了 `Required request body is missing` 异常。
- **更新**：
  - 更新了前端 `src/api/userController.ts` 文件中 `listUserVoByPage` 方法，手动将 `method: 'GET'` 修改为 `POST`，并将请求参数结构改为 `data: body` 传递 JSON。
  - 同步更新了 `src/admin/UserManagePage.vue` 中调用该 API 函数传参的部分，将对象平铺传入。









# iframe 缓存问题及其解决方案

## 问题现象

在使用 iframe 预览动态生成的 HTML/网页（例如在 `AppChatPage.vue` 中展示 AI 实时生成的网站预览）时，遇到了如下问题：

- 点击应用重新进入聊天页面时，即便后端已经生成了新的网页内容，iframe 依然展示第一次生成时的旧内容。
- 即使更新了 vue 组件绑定的 `:key` 来强制 iframe 卸载并重新渲染，iframe 内部看到的依然是过期的网页。

## 根本原因

大多数现代浏览器（如 Chrome, Safari）会对相同的 `src` 路径进行强烈的内容缓存，特别是在短时间内反复请求同一资源时。单纯销毁和重建带有相同 `src` 的 `<iframe>` DOM 节点并不能绕过这个 HTTP 层面的缓存策略，导致浏览器直接从硬盘或内存中调取旧的 HTML 页面而不会重新向服务器发起请求。

## 解决方案

**查询参数哈希/时间戳（Cache Busting）**

在每次需要强制 iframe 更新网页内容时，给它的 `src` URL 尾部拼接一个每次都不同的动态参数（如当前的时间戳毫秒数）。

**错误做法 (仍然被缓存)：**

```html
<iframe :key="refreshKey" :src="previewUrl" />
```

**正确做法 (能够绕过缓存)：**

```html
<iframe :key="refreshKey" :src="`${previewUrl}?t=${refreshKey}`" />
```

_(其中 `refreshKey` 每次刷新都会通过 `Date.now()` 赋予全新值)_

### 总结

处理 iframe 实时预览时，一定要在 URL 后面挂载随机数或者时间戳来打破浏览器的默认缓存行为，否则在前后端分离和静态站点托管架构下极易出现预览结果“不刷新”的体验Bug。