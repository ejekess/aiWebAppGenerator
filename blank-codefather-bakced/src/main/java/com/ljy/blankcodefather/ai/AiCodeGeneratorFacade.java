package com.ljy.blankcodefather.ai;

import cn.hutool.json.JSON;
import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.ai.model.HtmlCodeResult;
import com.ljy.blankcodefather.ai.model.MultiFileCodeResult;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.ai.model.message.AiResponseMessage;
import com.ljy.blankcodefather.ai.model.message.ThinkingMessage;

import com.ljy.blankcodefather.ai.model.message.ToolExecutedMessage;
import com.ljy.blankcodefather.ai.model.message.ToolRequestMessage;
import com.ljy.blankcodefather.ai.model.parse.CodeParserExecutor;
import com.ljy.blankcodefather.ai.model.saver.CodeFileSaverExecutor;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.model.enums.MessageTypeEnum;
import com.ljy.blankcodefather.service.ChatHistoryService;
import dev.langchain4j.service.TokenStream;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.View;
import reactor.core.publisher.Flux;

import java.io.File;


@Service
@Slf4j
public class AiCodeGeneratorFacade {
    @Resource
    private  AiCodeGeneratorServiceFactory aiCodeGeneratorServiceFactory;




    @Resource
    @Lazy
    private ChatHistoryService chatHistoryService;




    public File generateAndSaveCode(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "生成类型为空");
        }

        AiCodeGeneratorService aiCodeGeneratorService = aiCodeGeneratorServiceFactory.getAiCodeGeneratorService(appId);
        return switch (codeGenTypeEnum) {
            case HTML -> {
                HtmlCodeResult result = aiCodeGeneratorService.generateHtmlCode(userMessage);
                yield CodeFileSaverExecutor.executeSaver(result, codeGenTypeEnum, appId);
            }
            case MULTI_FILE ->
                    {
                        MultiFileCodeResult result = aiCodeGeneratorService.generateMultiFileCode(userMessage);
                        yield CodeFileSaverExecutor.executeSaver(result, codeGenTypeEnum, appId);
                    }
            default -> {
                String errorMessage = "不支持的生成类型：" + codeGenTypeEnum.getValue();
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, errorMessage);
            }
        };
    }

    public Flux<String> generateAndSaveCodeStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId, Long userMessageId, Long userId) {
        if( codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "生成类型为空");
        }

        log.info("开始生成代码，用户消息：{}", codeGenTypeEnum.getValue());
        // 调用工厂类获取模型实例
        AiCodeGeneratorService aiCodeGeneratorService = aiCodeGeneratorServiceFactory.getAiCodeGeneratorService(appId, codeGenTypeEnum);
        return switch (codeGenTypeEnum) {
            case HTML -> {
                Flux<String> codeStream = aiCodeGeneratorService.generateHtmlCodeStream(userMessage);

                yield parserAndSaveStream(codeStream, CodeGenTypeEnum.HTML, appId, userMessageId, userId);
            }
            case MULTI_FILE -> {
                Flux<String> codeStream = aiCodeGeneratorService.generateMultiFileCodeStream(userMessage);

                yield parserAndSaveStream(codeStream, CodeGenTypeEnum.MULTI_FILE, appId, userMessageId, userId);
            }
            case VUE_PROJECT -> {
                Flux<String> codeStream = processTokenStream(
                        aiCodeGeneratorService.generateVueProjectCodeStream(appId, userMessage)
                );
                yield parserAndSaveStream(codeStream, CodeGenTypeEnum.VUE_PROJECT, appId, userMessageId, userId);
            }
            default -> {
                String errorMessage = "AI回复失败:" + codeGenTypeEnum.getValue();
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, errorMessage);
            }
        };
    }

    private Flux<String> parserAndSaveStream(Flux<String> codeStream, CodeGenTypeEnum codeGenTypeEnum, Long appId, Long userMessageId, Long userId) {
        StringBuilder codeBuilder = new StringBuilder();
        return codeStream.doOnNext(
                // 实时收集代码流片段（仅消息事件）
                chunk -> { codeBuilder.append(chunk);
                }).doOnComplete(() -> {
            String completeCode = codeBuilder.toString();
            // 流式结束时，将收集的代码片段进行解析并保存
            try {
                if (codeGenTypeEnum == CodeGenTypeEnum.VUE_PROJECT) {
                    log.info("VUE_PROJECT 模式，文件已通过 FileWriteTool 直接写入");
                } else {
                    Object result = CodeParserExecutor.executeParser(completeCode, codeGenTypeEnum);
                    File saveDir = CodeFileSaverExecutor.executeSaver(result, codeGenTypeEnum, appId);
                    log.info("代码保存成功，保存目录：{}", saveDir.getAbsolutePath());
                }
            } catch (Exception e) {
                log.error("代码保存失败:{}", e.getMessage());
            }
        }).doOnError(throwable -> {
            log.error("代码生成失败:{}", throwable.getMessage());
            String errorMessage = "生成代码失败: " + throwable.getMessage();
            chatHistoryService.addChatHistory(appId, MessageTypeEnum.AI.getValue(), errorMessage, userMessageId, userId);
        });
    }

    /**
     * TokenStream 转换成 Flux<String>，包含 AI 文本与工具调用信息
     *
     * 仅被VUE_PROJECT 模式调用
     */
    private Flux<String> processTokenStream(TokenStream tokenStream) {
        return Flux.create(sink -> {
            tokenStream.onPartialResponse((String partialResponse) -> {
                       AiResponseMessage message = new AiResponseMessage(partialResponse);
                       sink.next(JSONUtil.toJsonStr( message));
                    })

                    // 获取深度思考信息
                    .onPartialThinking(partialThinking -> {
                        ThinkingMessage message = new ThinkingMessage(partialThinking.text());
                        sink.next(JSONUtil.toJsonStr(message));
                    })
                    .beforeToolExecution(before -> {
                        ToolRequestMessage toolRequestMessage= new ToolRequestMessage(before);
                        sink.next(JSONUtil.toJsonStr(toolRequestMessage));
                    })
                    .onToolExecuted(execution -> {
                        ToolExecutedMessage toolExecutedMessage = new ToolExecutedMessage(execution);
                        sink.next(JSONUtil.toJsonStr(toolExecutedMessage));
                    })
                    .onCompleteResponse(resp -> sink.complete())
                    .onError(error -> {
                        error.printStackTrace();
                        sink.error( error);
                    })
                    .start();
        });
    }
}
