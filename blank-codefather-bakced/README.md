
## 使用EventSourse流式输出的注意事项

原生 EventSource 没有 onclose ,连接断开（无论正常结束还是异常）通常都会走 onerror。
“正常结束”和“异常断开”在前端表现可能一样
>"服务端主动结束流、网络抖动、网关超时，都可能触发同样的错误回调，然后自动重连。

正确做法：应用层协议区分。后端在“正常结束”前发一个明确事件，比如：
event: done
data: {"reason":"completed"}
前端收到 done 后标记完成并 es.close()。

## 工具调用流式输出（Tool Call Streaming）

### 1. 使用方式（SSE）

接口：`GET /app/chat/gen/code?appId=xxx&message=xxx`

返回是 SSE 流，包含三类事件（事件名与 `StreamMessageTypeEnum` 一致）：

1. 文本事件（`event: ai_response`）
数据格式：
```
{
  "type": "ai_response",
  "result": "...模型文本分片..."
}
```
这是模型正常流式输出的文本片段。

2. 工具请求事件（`event: tool_request`）
数据格式：
```
{
  "type": "tool_request",
  "id": "tool_call_id",
  "name": "writeFile",
  "arguments": "{...}"
}
```
这些事件来自 LangChain4j 的 `TokenStream.beforeToolExecution` 回调。

3. 工具执行结果事件（`event: tool_executed`）
数据格式：
```
{
  "type": "tool_executed",
  "id": "tool_call_id",
  "name": "writeFile",
  "arguments": "{...}",
  "result": "SUCCESS: index.html"
}
```
这些事件来自 LangChain4j 的 `TokenStream.onToolExecuted` 回调。

4. 结束事件（`event: done`）
表示本次流式输出正常结束，前端可关闭连接。

补充说明：如果你需要“工具参数逐 token 流式输出”（例如 `onPartialToolCall` 级别），需要使用更底层的 `StreamingChatResponseHandler` 接口自行接管流式解析和工具执行流程，`TokenStream` 只提供工具开始/结束回调，不提供工具参数的逐 token 事件。

### 2. 运行与调试流程（建议）

1. 启动后端服务（常规 Spring Boot 启动方式）。  
2. 前端使用 `EventSource` 连接 `/app/chat/gen/code`。  
3. 监听：
   - `ai_response` 事件：拼接展示模型输出  
   - `tool_request` 事件：展示即将执行的工具调用  
   - `tool_executed` 事件：展示工具执行结果  
   - `done` 事件：关闭 SSE 连接  


## 方案部署
### 返回给前端部署的网页:
ResponseEntity<Resource>:

ResponseEntity是一套支持自定义的Http响应对象，用于封装响应数据，比如响应头、响应体、响应状态码等信息。

Resource是一个万能文件袋,提供各类文档数据更高级的封装,比如: 文件、图片、视频、音频、文本、流等等。
### 相关文件:

1. tmp/code_output/: 提取大模型返回的json字段, 并保存为真正的网页文件: html 或者 multiFile + 雪花ID文件夹下
2. tmp/code_deploy/: 将code_output/ 下的文件部署到该文件夹下,,第一次部署时会生成deployKey,用deployKey代替原本命名下的文件夹


## 有关前端Vibe Coding的技巧:

prompt设计:参考相关大厂产品的设计网页布局,给ai提供参考图片,同时附上参考图片中的组件+位置布局、风格等的描述
明确每个页面的需求,明确用户还是管理员界面,给出后端对应的openapi对接接口

## 问题排查与修复记录

### 修复 LangChain4j `RedisChatMemoryStore` 导致的 `ERR unknown command JSON.GET` 错误

**问题描述：**
使用 `@langchain4j-community-redis` 提供的 `RedisChatMemoryStore` 存储聊天记录时，抛出 `JedisDataException: ERR unknown command JSON.GET` 异常。

**原因分析：**
官方默认的 `RedisChatMemoryStore` 实现依赖于 Redis 的 **RedisJSON** 模块（通过 `JSON.GET` / `JSON.SET` 命令）。如果使用的标准 Redis 服务没有安装此模块（如常见的简单部署或基础云服务 Redis），则会直接报错，导致无法正常存取对话上下文。

**解决方案：**
移除了对原生 `RedisChatMemoryStore` 的直接使用，改用 Spring Data Redis 内置的 `StringRedisTemplate` 自定义实现了 `ChatMemoryStore` 接口。
- 手动对 `ChatMessage` 列表进行 JSON 序列化和反序列化。
- 将复杂对象转换为标准的 Redis String 结构（使用常规的 `GET` / `SET` 搭配 TTL）进行存储。
- 摆脱了对外部 RedisJSON 模块的强制依赖，提升了系统的兼容性。



## ToolExecutionRequest && BeforeToolExecution

ToolExecutionRequest: 大模型发起的工具调用请求的纯数据载体, 仅读取,包含三个核心字段:

| 字段	              | 类型	     |作用
|:-----------------|:--------|:----
| id	              | String	 |    工具调用的唯一 ID（部分模型可能省略）
| name	            | String	 | 要调用的工具名称（如 getWeather）
| arguments        |String	|工具入参，JSON 格式字符串（如 {"city":"北京"
<br>
BeforeToolExecution:
工具执行前的「上下文包裹对象」，它把 ToolExecutionRequest 包在里面，还给你提供了干预工具执行流程的能力

| 方法	        |作用  
|:-----------|:----|
| request()	 |获取里面的 ToolExecutionRequest（只读）
|modifyArguments(String newArguments)	|修改工具的入参（传新的 JSON 字符串）	
|skipExecution(String result)	|跳过工具执行，直接把 result 返回给大模型	