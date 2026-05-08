package com.ljy.blankcodefather.ai;

import com.ljy.blankcodefather.ai.model.HtmlCodeResult;
import com.ljy.blankcodefather.ai.model.MultiFileCodeResult;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.ai.model.parse.CodeParserExecutor;
import com.ljy.blankcodefather.ai.model.saver.CodeFileSaverExecutor;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import dev.langchain4j.service.TokenStream;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.File;


@Service
@Slf4j
public class AiCodeGeneratorFacade {
    @Resource
    private AiCodeGeneratorServiceFactory aiCodeGeneratorServiceFactory;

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

    public Flux<String> generateAndSaveCodeTextStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "生成类型为空");
        }
        log.info("开始生成代码，用户消息：{}", codeGenTypeEnum.getValue());
        AiCodeGeneratorService aiCodeGeneratorService = aiCodeGeneratorServiceFactory.getAiCodeGeneratorService(appId, codeGenTypeEnum);
        return switch (codeGenTypeEnum) {
            case HTML -> parserAndSaveStream(aiCodeGeneratorService.generateHtmlCodeStream(userMessage), CodeGenTypeEnum.HTML, appId);
            case MULTI_FILE -> parserAndSaveStream(aiCodeGeneratorService.generateMultiFileCodeStream(userMessage), CodeGenTypeEnum.MULTI_FILE, appId);
            default -> throw new BusinessException(ErrorCode.SYSTEM_ERROR, "该类型不支持纯文本流生成: " + codeGenTypeEnum.getValue());
        };
    }

    public TokenStream generateVueProjectCodeStream(Long appId, String userMessage) {
        AiCodeGeneratorService aiCodeGeneratorService = aiCodeGeneratorServiceFactory.getAiCodeGeneratorService(appId, CodeGenTypeEnum.VUE_PROJECT);
        return aiCodeGeneratorService.generateVueProjectCodeStream(appId, userMessage);
    }

    private Flux<String> parserAndSaveStream(Flux<String> codeStream, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        StringBuilder codeBuilder = new StringBuilder();
        return codeStream.doOnNext(chunk -> codeBuilder.append(chunk))
                .doOnComplete(() -> {
            String completeCode = codeBuilder.toString();
            try {
                Object result = CodeParserExecutor.executeParser(completeCode, codeGenTypeEnum);
                File saveDir = CodeFileSaverExecutor.executeSaver(result, codeGenTypeEnum, appId);
                log.info("代码保存成功，保存目录：{}", saveDir.getAbsolutePath());
            } catch (Exception e) {
                log.error("代码保存失败:{}", e.getMessage(), e);
            }
        });
    }
}
