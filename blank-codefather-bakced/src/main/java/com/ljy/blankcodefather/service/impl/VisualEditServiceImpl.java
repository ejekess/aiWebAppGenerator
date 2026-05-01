package com.ljy.blankcodefather.service.impl;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.ai.AiCodeGeneratorService;
import com.ljy.blankcodefather.ai.AiCodeGeneratorServiceFactory;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.ai.model.message.*;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditContext;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditResult;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.model.enums.MessageTypeEnum;
import com.ljy.blankcodefather.service.ChatHistoryService;
import com.ljy.blankcodefather.service.VisualEditService;
import dev.langchain4j.service.TokenStream;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 页面片段编辑编排层。
 * 只负责驱动 AI + 工具流，不再引入额外结果包装类。
 */
@Slf4j
@Service
public class VisualEditServiceImpl implements VisualEditService {

    @Resource
    private AiCodeGeneratorServiceFactory aiCodeGeneratorServiceFactory;

    @Resource
    private ChatHistoryService chatHistoryService;

    @Resource
    private VisualEditWorkspaceService visualEditWorkspaceService;

    @Override
    public Flux<String> editAppComponent(App app, VisualEditContext context, String userMessage, User loginUser) {
        return Flux.create(sink -> {
            StringBuilder thinkingBuilder = new StringBuilder();
            StringBuilder toolTraceBuilder = new StringBuilder();
            StringBuilder assistantResponseBuilder = new StringBuilder();
            CodeGenTypeEnum codeGenType = CodeGenTypeEnum.getEnumByValue(app.getCodeGenType());

            try {
                if (codeGenType == null) {
                    throw new BusinessException(ErrorCode.SYSTEM_ERROR, "应用代码类型不存在");
                }

                // 参数检查
                if (StrUtil.isBlank(context.getCodeGenType())) {
                    return;
                }
                if (!StrUtil.equals(context.getCodeGenType(), codeGenType.getValue()))
                {
                    throw new BusinessException(ErrorCode.PARAM_ERROR, "页面类型与应用真实类型不一致");
                }

                // 定位组件的源文件夹
                visualEditWorkspaceService.openSession(app.getId(), codeGenType, context);

                // 获得工厂提供的对应服务的ai实例
                AiCodeGeneratorService aiService = aiCodeGeneratorServiceFactory.getVisualEditAiService(app.getId(), codeGenType);

                // 收集ai流式回答,并整理成: 深度思考 , 工具请求, 工具结果等实现内容
                collectAiResponse(
                        // 规范用户提示词
                        aiService.generateEditCodeStream(app.getId(), buildAiUserPrompt(codeGenType, context, userMessage)),
                        sink,
                        thinkingBuilder,
                        toolTraceBuilder,
                        assistantResponseBuilder
                );

                String rawAssistantMessage = assistantResponseBuilder.toString().trim();


                VisualEditResult resultMeta = visualEditWorkspaceService.buildFinalMeta(app.getId());
                String persistedAssistantMessage = decorateAssistantMessage(resultMeta, rawAssistantMessage);


                chatHistoryService.addChatHistory(
                        app.getId(),
                        MessageTypeEnum.AI.getValue(),
                        // 持久化存储,按照固定格式
                        buildPersistedAiResponse(thinkingBuilder, toolTraceBuilder, persistedAssistantMessage),
                        null,
                        loginUser.getId()
                );


                sink.next(ClientStreamMessage.PREFIX + JSONUtil.toJsonStr(new VisualEditResultMessage(
                        resultMeta.getSummary(),
                        resultMeta
                )));
                sink.complete();
            } catch (Exception error) {
                log.error("可视化编辑失败 | appId: {}", app.getId(), error);
                String summary = StrUtil.blankToDefault(error.getMessage(), "可视化编辑失败");
                String assistantMessage = buildFailedAssistantMessage(summary, context, userMessage);
                chatHistoryService.addChatHistory(
                        app.getId(),
                        MessageTypeEnum.AI.getValue(),
                        buildPersistedAiResponse(thinkingBuilder, toolTraceBuilder, assistantMessage),
                        null,
                        loginUser.getId()
                );

                VisualEditResult meta = new VisualEditResult();
                meta.setStatus("failed");
                meta.setSummary(summary);
                meta.setEditedFilePaths(List.of());
                meta.setSuccess(false);
                sink.next(ClientStreamMessage.PREFIX + JSONUtil.toJsonStr(new VisualEditResultMessage(summary, meta)));
                sink.complete();
            } finally {
                visualEditWorkspaceService.closeSession(app.getId());
            }
        });
    }


    /**
     * 将前端组件编辑信息context表述成更清晰的ai对话消息
     * @param codeGenType
     * @param context
     * @param userMessage
     * @return
     */

    private String buildAiUserPrompt(CodeGenTypeEnum codeGenType, VisualEditContext context, String userMessage) {
        return """
                【编辑模式】页面片段级可视化编辑
                【应用类型】%s
                【用户诉求】%s
                【选中元素标签】%s
                【选中元素文本】%s
                【CSS选择器】%s
                【DOM路径】%s
                【元素HTML】%s
                【容器选择器】%s
                【容器文本摘要】%s
                【页面路径】%s
                【优先源码文件】%s

                请严格走工具链完成修改，不要凭空假设文件内容。
                """.formatted(
                codeGenType.getValue(),
                userMessage,
                StrUtil.blankToDefault(context.getElementTag(), "-"),
                StrUtil.blankToDefault(context.getElementText(), "-"),
                StrUtil.blankToDefault(context.getCssSelector(), "-"),
                StrUtil.blankToDefault(context.getDomPath(), "-"),
                StrUtil.blankToDefault(context.getOuterHtml(), "-"),
                StrUtil.blankToDefault(context.getContainerSelector(), "-"),
                StrUtil.blankToDefault(context.getContainerTextSummary(), "-"),
                StrUtil.blankToDefault(context.getPagePath(), "-"),
                StrUtil.blankToDefault(context.getSourceFilePath(), "-")
        ).trim();
    }

    /**
     * 规范化流式输出
     * @param tokenStream
     * @param sink
     * @param thinkingBuilder
     * @param toolTraceBuilder
     * @param assistantResponseBuilder
     */
    private void collectAiResponse(
            TokenStream tokenStream,
            FluxSink<String> sink,
            StringBuilder thinkingBuilder,
            StringBuilder toolTraceBuilder,
            StringBuilder assistantResponseBuilder
    ) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        tokenStream.onPartialResponse(partialResponse -> {
                    assistantResponseBuilder.append(partialResponse);
                    sink.next(ClientStreamMessage.encode(StreamMessageTypeEnum.AI_RESPONSE.getText(), partialResponse));
                })
                .onPartialThinking(partialThinking -> {
                    String thinkingText = partialThinking.text();
                    thinkingBuilder.append(thinkingText);
                    sink.next(ClientStreamMessage.encode(StreamMessageTypeEnum.THINKING.getText(), thinkingText));
                })
                .beforeToolExecution(before -> {
                    String toolName = before.request().name();
                    String arguments = before.request().arguments();
                    toolTraceBuilder.append(toolName).append(": ").append(arguments).append("\n");
                    sink.next(ClientStreamMessage.encode(StreamMessageTypeEnum.TOOL_REQUEST.getText(), "\n[选择工具] " + toolName + "\n"));
                })
                .onToolExecuted(execution -> {
                    String toolName = execution.request().name();
                    String arguments = execution.request().arguments();
                    String result = StrUtil.blankToDefault(execution.result(), "(empty)");
                    toolTraceBuilder.append(toolName).append(" → ").append(result).append("\n");
                    String displayText = buildToolExecutedDisplay(toolName, arguments, result);
                    sink.next(ClientStreamMessage.encode(StreamMessageTypeEnum.TOOL_EXECUTED.getText(), displayText));
                })
                .onCompleteResponse(response -> future.complete(null))
                .onError(future::completeExceptionally)
                .start();

        try {
            future.get(10, TimeUnit.MINUTES);
        } catch (TimeoutException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "等待 AI 可视化编辑结果超时");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "等待 AI 可视化编辑结果被中断");
        } catch (ExecutionException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 可视化编辑失败: " + e.getCause().getMessage());
        }
    }

    private String decorateAssistantMessage(VisualEditResult resultMeta, String rawAssistantMessage) {
        String status = resultMeta.getStatus();
        String summary = resultMeta.getSummary();
        boolean success = resultMeta.isSuccess();
        if (success) {
            return StrUtil.blankToDefault(rawAssistantMessage, summary);
        }
        if (StrUtil.isBlank(rawAssistantMessage)) {
            return """
                    ## 可视化编辑结果

                    - 状态：%s
                    - 摘要：%s
                    """.formatted(status, summary).trim();
        }
        return """
                %s

                [系统结果]
                - 状态：%s
                - 摘要：%s
                """.formatted(rawAssistantMessage, status, summary).trim();
    }

    private String buildPersistedAiResponse(StringBuilder thinkingBuilder, StringBuilder toolTraceBuilder, String assistantMessage) {
        StringBuilder builder = new StringBuilder();
        if (!thinkingBuilder.isEmpty()) {
            builder.append("""
                    <thinking>
                    %s
                    </thinking>

                    """.formatted(thinkingBuilder));
        }
        if (!toolTraceBuilder.isEmpty()) {
            builder.append(toolTraceBuilder).append("\n");
        }
        builder.append(StrUtil.blankToDefault(assistantMessage, "可视化编辑完成"));
        return builder.toString().trim();
    }

    private String buildFailedAssistantMessage(String summary, VisualEditContext context, String userMessage) {
        return """
                ## 可视化编辑结果

                - 状态：失败
                - 诉求：%s
                - 目标元素：`%s`
                - 选择器：`%s`
                - 原因：%s
                """.formatted(
                userMessage,
                StrUtil.blankToDefault(context == null ? null : context.getElementTag(), "-"),
                StrUtil.blankToDefault(
                        context == null ? null : context.getCssSelector(),
                        StrUtil.blankToDefault(context == null ? null : context.getDomPath(), "-")
                ),
                summary
        ).trim();
    }

    /**
     * 构造工具执行后的展示文本，与生成模式的 Markdown 代码块风格保持一致。
     * applyEditedFiles 会解析 fileBlocks 协议，按文件路径 + 代码块展示。
     */
    private String buildToolExecutedDisplay(String toolName, String arguments, String result) {
        if ("applyEditedFiles".equals(toolName)) {
            List<ExtractedFileBlock> blocks = parseFileBlocks(arguments);
            if (!blocks.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (ExtractedFileBlock block : blocks) {
                    String suffix = FileUtil.getSuffix(block.filePath);
                    sb.append("[工具调用] 写入文件 ").append(block.filePath).append("\n");
                    sb.append("```").append(suffix).append("\n");
                    sb.append(block.content).append("\n");
                    sb.append("```\n\n");
                }
                return "\n" + sb + "\n";
            }
        }
        return "\n[工具调用] " + toolName + "\n```\n" + result + "\n```\n";
    }

    /**
     * 从 applyEditedFiles 的 fileBlocks 参数中提取文件路径和内容。
     * 格式：FILE_PATH: path\nFILE_CONTENT:\ncontent\n<<<END_FILE>>>
     */
    private List<ExtractedFileBlock> parseFileBlocks(String fileBlocks) {
        List<ExtractedFileBlock> blocks = new ArrayList<>();
        if (StrUtil.isBlank(fileBlocks)) {
            return blocks;
        }
        String normalized = fileBlocks.replace("\r\n", "\n").trim();
        int pos = 0;
        while (pos < normalized.length()) {
            int pathIdx = normalized.indexOf("FILE_PATH:", pos);
            if (pathIdx < 0) break;
            int pathEnd = normalized.indexOf('\n', pathIdx);
            if (pathEnd < 0) break;
            String filePath = normalized.substring(pathIdx + "FILE_PATH:".length(), pathEnd).trim();

            int contentIdx = normalized.indexOf("FILE_CONTENT:", pathEnd);
            if (contentIdx < 0) break;
            int contentStart = normalized.indexOf('\n', contentIdx);
            if (contentStart < 0) break;
            contentStart++;

            int endIdx = normalized.indexOf("<<<END_FILE>>>", contentStart);
            String content;
            if (endIdx >= 0) {
                content = normalized.substring(contentStart, endIdx).trim();
                pos = endIdx + "<<<END_FILE>>>".length();
            } else {
                content = normalized.substring(contentStart).trim();
                pos = normalized.length();
            }
            blocks.add(new ExtractedFileBlock(filePath, content));
        }
        return blocks;
    }

    private record ExtractedFileBlock(String filePath, String content) {
    }

}
