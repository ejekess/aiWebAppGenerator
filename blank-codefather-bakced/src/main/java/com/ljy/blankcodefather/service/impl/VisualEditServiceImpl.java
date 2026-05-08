package com.ljy.blankcodefather.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.ai.AiCodeGeneratorService;
import com.ljy.blankcodefather.ai.AiCodeGeneratorServiceFactory;
import com.ljy.blankcodefather.ai.conversation.ConversationAssembler;
import com.ljy.blankcodefather.ai.conversation.ToolDisplayFormatter;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditContext;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditResult;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlock;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlockTypeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationModeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ReplayPart;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.service.VisualEditService;
import com.ljy.blankcodefather.utils.VisualEditPromptComposer;
import dev.langchain4j.service.TokenStream;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
public class VisualEditServiceImpl implements VisualEditService {

    @Resource
    private AiCodeGeneratorServiceFactory aiCodeGeneratorServiceFactory;

    @Resource
    private ConversationAssembler conversationAssembler;

    @Resource
    private ToolDisplayFormatter toolDisplayFormatter;

    @Resource
    private VisualEditWorkspaceService visualEditWorkspaceService;

    @Resource
    private VisualEditPromptComposer visualEditPromptComposer;

    @Override
    public Flux<String> editAppComponent(App app, VisualEditContext context, String userMessage, User loginUser) {
        return Flux.create(sink -> {
            CodeGenTypeEnum codeGenType = CodeGenTypeEnum.getEnumByValue(app.getCodeGenType());
            throwIfInvalid(context, codeGenType);

            ConversationAssembler.AssistantTurnState state =
                    conversationAssembler.beginAssistantTurn(app.getId(), loginUser.getId(), ConversationModeEnum.VISUAL_EDIT);
            sink.next(conversationAssembler.encodeStart(state));

            try {
                visualEditWorkspaceService.openSession(app.getId(), codeGenType, context);
                AiCodeGeneratorService aiService = aiCodeGeneratorServiceFactory.getVisualEditAiService(app.getId(), codeGenType);
                TokenStream tokenStream = aiService.generateEditCodeStream(
                        app.getId(),
                        visualEditPromptComposer.buildModelPrompt(codeGenType, context, userMessage)
                );
                streamVisualEditToken(state, tokenStream, app, sink);
            } catch (Exception e) {
                log.error("可视化编辑失败 | appId: {}", app.getId(), e);
                visualEditWorkspaceService.closeSession(app.getId());
                handleVisualEditFailure(state, sink, normalizeAiErrorMessage(e));
            }
        });
    }

    private void throwIfInvalid(VisualEditContext context, CodeGenTypeEnum codeGenType) {
        if (codeGenType == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "应用代码类型不存在");
        }
        if (context == null || StrUtil.isBlank(context.getCodeGenType())) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "页面类型不能为空");
        }
        if (!StrUtil.equals(context.getCodeGenType(), codeGenType.getValue())) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "页面类型与应用真实类型不一致");
        }
    }

    private void streamVisualEditToken(ConversationAssembler.AssistantTurnState state, TokenStream tokenStream, App app,
                                       reactor.core.publisher.FluxSink<String> sink) {
        tokenStream.onPartialResponse(partialResponse -> {
                    int textIndex = conversationAssembler.ensureStreamingBlock(state, ConversationBlockTypeEnum.TEXT);
                    if (!state.getEmittedBlockIndexes().contains(textIndex)) {
                        sink.next(conversationAssembler.encodeBlock(state, textIndex));
                    }
                    conversationAssembler.appendDelta(state, textIndex, partialResponse);
                    sink.next(conversationAssembler.encodeDelta(state, textIndex, partialResponse));
                })
                .onPartialThinking(partialThinking -> {
                    int thinkingIndex = conversationAssembler.ensureStreamingBlock(state, ConversationBlockTypeEnum.THINKING);
                    if (!state.getEmittedBlockIndexes().contains(thinkingIndex)) {
                        sink.next(conversationAssembler.encodeBlock(state, thinkingIndex));
                    }
                    String delta = partialThinking.text();
                    conversationAssembler.appendDelta(state, thinkingIndex, delta);
                    sink.next(conversationAssembler.encodeDelta(state, thinkingIndex, delta));
                })
                .beforeToolExecution(before -> {
                    int index = conversationAssembler.addBlock(
                            state,
                            ConversationBlock.toolCall(before.request().id(), before.request().name(), before.request().arguments()),
                            ReplayPart.toolCall(before.request().id(), before.request().name(), before.request().arguments())
                    );
                    sink.next(conversationAssembler.encodeBlock(state, index));
                })
                .onToolExecuted(execution -> {
                    String rendered = toolDisplayFormatter.renderToolResult(
                            execution.request().name(),
                            execution.request().arguments(),
                            execution.result()
                    );
                    int index = conversationAssembler.addBlock(
                            state,
                            ConversationBlock.toolResult(execution.request().id(), rendered),
                            ReplayPart.toolResult(execution.request().id(), rendered)
                    );
                    sink.next(conversationAssembler.encodeBlock(state, index));
                })
                .onCompleteResponse(response -> {
                    try {
                        VisualEditResult resultMeta = visualEditWorkspaceService.buildFinalMeta(app.getId());
                        List<ConversationBlock> finalBlocks = List.of(
                                ConversationBlock.result(
                                        "visual_edit",
                                        resultMeta.getStatus(),
                                        resultMeta.getSummary(),
                                        toResultData(resultMeta)
                                )
                        );
                        conversationAssembler.addFinalBlocks(state, finalBlocks);
                        for (int index = 0; index < state.getBlocks().size(); index++) {
                            if (!state.getEmittedBlockIndexes().contains(index)) {
                                sink.next(conversationAssembler.encodeBlock(state, index));
                            }
                        }
                        conversationAssembler.persist(state);
                        sink.next(conversationAssembler.encodeDone(state));
                        sink.complete();
                    } catch (Exception error) {
                        log.error("可视化编辑收尾失败 | appId: {}", app.getId(), error);
                        handleVisualEditFailure(state, sink, normalizeAiErrorMessage(error));
                    } finally {
                        visualEditWorkspaceService.closeSession(app.getId());
                    }
                })
                .onError(error -> {
                    log.error("可视化编辑失败 | appId: {}", app.getId(), error);
                    handleVisualEditFailure(state, sink, normalizeAiErrorMessage(error));
                    visualEditWorkspaceService.closeSession(app.getId());
                })
                .start();
    }

    private Map<String, Object> toResultData(VisualEditResult resultMeta) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("editedFilePaths", resultMeta.getEditedFilePaths());
        data.put("success", resultMeta.isSuccess());
        data.put("status", resultMeta.getStatus());
        data.put("summary", resultMeta.getSummary());
        return data;
    }

    private void handleVisualEditFailure(ConversationAssembler.AssistantTurnState state,
                                         reactor.core.publisher.FluxSink<String> sink,
                                         String summary) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", false);
        data.put("status", "failed");
        data.put("summary", summary);
        data.put("editedFilePaths", List.of());

        if (state.getBlocks().isEmpty() || !"result".equals(state.getBlocks().get(state.getBlocks().size() - 1).getType())) {
            int index = conversationAssembler.addBlock(
                    state,
                    ConversationBlock.result("visual_edit", "failed", summary, data),
                    null
            );
            sink.next(conversationAssembler.encodeBlock(state, index));
        }
        conversationAssembler.persist(state);
        sink.next(conversationAssembler.encodeError(state, String.valueOf(ErrorCode.SYSTEM_ERROR.getCode()), summary));
        sink.complete();
    }

    private String normalizeAiErrorMessage(Throwable throwable) {
        String rawMessage = throwable == null ? null : throwable.getMessage();
        if (StrUtil.isBlank(rawMessage)) {
            return "AI 服务暂时不可用，请稍后重试";
        }

        String errorCode = extractAiErrorField(rawMessage, "code");
        String providerMessage = extractAiErrorField(rawMessage, "message");
        String normalizedErrorCode = StrUtil.blankToDefault(errorCode, "").toLowerCase(Locale.ROOT);

        if (normalizedErrorCode.contains("accountoverdue")) {
            return "AI 供应商账户已欠费，请充值或更换可用的 API Key 后重试";
        }
        if (normalizedErrorCode.contains("invalidendpointormodel.notfound")) {
            return "当前配置的模型或接口不存在，请检查 modelName、baseUrl 和供应商是否匹配";
        }
        if (normalizedErrorCode.contains("unauthorized") || normalizedErrorCode.contains("invalidapikey")) {
            return "AI API Key 无效或未授权，请检查配置后重试";
        }
        if (normalizedErrorCode.contains("ratelimit") || normalizedErrorCode.contains("toomanyrequests")) {
            return "AI 请求过于频繁，请稍后重试";
        }
        if (StrUtil.isNotBlank(providerMessage)) {
            return providerMessage;
        }
        return rawMessage;
    }

    private String extractAiErrorField(String rawMessage, String fieldName) {
        if (StrUtil.isBlank(rawMessage) || !JSONUtil.isTypeJSON(rawMessage)) {
            return null;
        }
        try {
            return JSONUtil.parseObj(rawMessage)
                    .getJSONObject("error")
                    .getStr(fieldName);
        } catch (Exception ignored) {
            return null;
        }
    }
}
