package com.ljy.blankcodefather.ai.model.core.handler;


import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.ai.model.core.builder.VueProjectBuilder;
import com.ljy.blankcodefather.ai.model.message.ClientStreamMessage;
import com.ljy.blankcodefather.ai.model.message.*;
import com.ljy.blankcodefather.constant.AppConstant;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.model.enums.MessageTypeEnum;
import com.ljy.blankcodefather.service.ChatHistoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.HashSet;
import java.util.Set;

/**
 * JSON消息流处理
 * 处理VUE_PROJECT模式下的消息流,包含工具调用信息
 */
@Slf4j
@Component
public class JsonMessageStreamHandler {

    @Resource
    private VueProjectBuilder vueProjectBuilder;

    public Flux<String> handle(Flux<String> originFlux, ChatHistoryService chatHistoryService, long appId, User loginUser) {
            StringBuilder chatHistoryStringBuilder = new StringBuilder();
            StringBuilder thinkingStringBuilder = new StringBuilder();
            Set<String> seenToolIds = new HashSet<>();
            return originFlux
                    .map(chunk -> {
                        // 解析JSON数据块
                        return handleJsonMessageChunk(chunk, chatHistoryStringBuilder, thinkingStringBuilder, seenToolIds);
                    })
                    .filter(StrUtil::isNotEmpty)
                    .doOnComplete(() -> {
                        // 将完整的聊天记录保存到数据库
                        String aiResponse = buildPersistedAiResponse(thinkingStringBuilder, chatHistoryStringBuilder);
                        // TODO: parentId目前表示0
                        chatHistoryService.addChatHistory(appId, MessageTypeEnum.AI.getValue(), aiResponse , null,  loginUser.getId());

                        // 本地构建vue项目
                        String filePath = AppConstant.CODE_OUTPUT_ROOT_DIR + "/vue_project_" + appId;
                        vueProjectBuilder.buildProjectAsync(filePath);
                    })
                    .doOnError(e -> {
                        String errorMessage = "解析JSON数据块时出错: " + e.getMessage();
                        chatHistoryService.addChatHistory(appId, MessageTypeEnum.AI.getValue(), errorMessage , 0L,  loginUser.getId());
                    });
    }

    /**
     * 解析并收集TokenStream中的工具调用信息
     */
    private String handleJsonMessageChunk(String chunk, StringBuilder chatHistoryStringBuilder, StringBuilder thinkingStringBuilder, Set<String> seenToolIds) {
        // 解析 JSON 为指定的StreamMessage对象
        StreamMessage streamMessage = JSONUtil.toBean(chunk, StreamMessage.class);
        StreamMessageTypeEnum typeEnum = StreamMessageTypeEnum.getEnumByValue(streamMessage.getType());

        switch (typeEnum) {
            case AI_RESPONSE -> {
                AiResponseMessage aiMessage = JSONUtil.toBean(chunk, AiResponseMessage.class);
                String data = aiMessage.getResult();
                // 直接拼接响应
                chatHistoryStringBuilder.append(data);
                return ClientStreamMessage.encode(StreamMessageTypeEnum.AI_RESPONSE.getText(), data);
            }
            case THINKING -> {
                ThinkingMessage thinkingMessage = JSONUtil.toBean(chunk, ThinkingMessage.class);
                String reasoning = thinkingMessage.getReasoning();
                thinkingStringBuilder.append(reasoning);
                return ClientStreamMessage.encode(StreamMessageTypeEnum.THINKING.getText(), reasoning);
            }
            case TOOL_REQUEST -> {
                ToolRequestMessage toolRequestMessage = JSONUtil.toBean(chunk, ToolRequestMessage.class);

                String toolId = toolRequestMessage.getId();
                // 检查是否是第一次看到这个工具 ID
                if (toolId != null && !seenToolIds.contains(toolId)) {
                    // 第一次调用这个工具，记录 ID 并完整返回工具信息
                    seenToolIds.add(toolId);
                    return ClientStreamMessage.encode(StreamMessageTypeEnum.TOOL_REQUEST.getText(), "\n[选择工具] 写入文件\n");
                } else {
                    // 不是第一次调用这个工具，直接返回空
                    return "";
                }
            }
            case TOOL_EXECUTED -> {
                ToolExecutedMessage toolExecutedMessage = JSONUtil.toBean(chunk, ToolExecutedMessage.class);

                JSONObject jsonObject = JSONUtil.parseObj(toolExecutedMessage.getArguments());
                ToolFilePreview toolFilePreview = parseToolFilePreview(jsonObject);
                String relativeFilePath = toolFilePreview.relativeFilePath();
                String suffix = FileUtil.getSuffix(relativeFilePath);
                String content = toolFilePreview.content();
                String result = String.format("""
                        [工具调用] 写入文件 %s
                        ```%s
                        %s
                        ```
                        """, relativeFilePath, suffix, content);
                // 输出前端和要持久化的内容
                String output = String.format("\n%s\n", result);
                chatHistoryStringBuilder.append(output);
                return ClientStreamMessage.encode(StreamMessageTypeEnum.TOOL_EXECUTED.getText(), output);
            }
            default -> {
                log.error("不支持的消息类型: {}", typeEnum);
                return "";
            }
        }
    }

    /**
     * 兼容两种工具参数协议：
     * 1. 旧协议：relativeFilePath + content
     * 2. 新协议：单参数 fileBlock
     */
    private ToolFilePreview parseToolFilePreview(JSONObject jsonObject) {
        String relativeFilePath = jsonObject.getStr("relativeFilePath");
        if (StrUtil.isNotBlank(relativeFilePath)) {
            String content = formatToolContent(relativeFilePath, jsonObject.get("content"));
            return new ToolFilePreview(relativeFilePath, content);
        }

        String fileBlock = jsonObject.getStr("fileBlock");
        ParsedFileBlock parsedFileBlock = parseFileBlock(fileBlock);
        if (parsedFileBlock != null) {
            String content = formatToolContent(parsedFileBlock.relativeFilePath(), parsedFileBlock.content());
            return new ToolFilePreview(parsedFileBlock.relativeFilePath(), content);
        }

        return new ToolFilePreview("unknown-file.txt", JSONUtil.toJsonPrettyStr(jsonObject));
    }

    /**
     * 工具参数里的 content 有时会被模型按对象传入。
     * 这里做一个轻量兜底，保证前端看到的是更接近文件原文的内容。
     */
    private String formatToolContent(String relativeFilePath, Object content) {
        if (content == null) {
            return "";
        }
        if (content instanceof CharSequence text) {
            String contentText = text.toString();
            if (isJsonFile(relativeFilePath) && JSONUtil.isTypeJSON(contentText)) {
                return JSONUtil.toJsonPrettyStr(JSONUtil.parse(contentText));
            }
            return contentText;
        }
        if (isJsonFile(relativeFilePath)) {
            return JSONUtil.toJsonPrettyStr(content);
        }
        return JSONUtil.toJsonStr(content);
    }

    private boolean isJsonFile(String relativeFilePath) {
        return StrUtil.isNotBlank(relativeFilePath) && relativeFilePath.toLowerCase().endsWith(".json");
    }

    private ParsedFileBlock parseFileBlock(String fileBlock) {
        if (StrUtil.isBlank(fileBlock)) {
            return null;
        }

        String normalizedBlock = fileBlock.replace("\r\n", "\n").trim();
        String[] pathMarkers = {"FILE_PATH:", "PATH:"};
        String[] contentMarkers = {"\nFILE_CONTENT:\n", "\nCONTENT:\n"};

        for (String pathMarker : pathMarkers) {
            if (!normalizedBlock.startsWith(pathMarker)) {
                continue;
            }
            int pathEnd = normalizedBlock.indexOf('\n');
            if (pathEnd < 0) {
                return null;
            }

            String relativeFilePath = normalizedBlock.substring(pathMarker.length(), pathEnd).trim();
            if (StrUtil.isBlank(relativeFilePath)) {
                return null;
            }

            for (String contentMarker : contentMarkers) {
                int contentStart = normalizedBlock.indexOf(contentMarker);
                if (contentStart >= 0) {
                    String content = normalizedBlock.substring(contentStart + contentMarker.length());
                    return new ParsedFileBlock(relativeFilePath, content);
                }
            }
            return null;
        }
        return null;
    }

    /**
     * 先把 thinking 用简单标记串起来存进历史消息中，
     * 后续前端可以据此把历史里的思考过程也折叠展示出来。
     */
    private String buildPersistedAiResponse(StringBuilder thinkingStringBuilder, StringBuilder chatHistoryStringBuilder) {
        if (thinkingStringBuilder.isEmpty()) {
            return chatHistoryStringBuilder.toString();
        }
        return String.format("""
                <thinking>
                %s
                </thinking>
                %s
                """, thinkingStringBuilder, chatHistoryStringBuilder);
    }

    private record ParsedFileBlock(String relativeFilePath, String content) {
    }

    private record ToolFilePreview(String relativeFilePath, String content) {
    }
}
