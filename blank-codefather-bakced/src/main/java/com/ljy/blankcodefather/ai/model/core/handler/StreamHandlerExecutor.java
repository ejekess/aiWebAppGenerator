package com.ljy.blankcodefather.ai.model.core.handler;

import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.service.ChatHistoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 流处理器执行器
 * 根据代码生成创建合适的留处理器
 *
 * 1. FLux<String> 流(HTML,MULTIFILE) -> SimpleTextStreamHandler
 * 2. Flux<String> TokenStream -> JsonMessageStreamHandler
 *
 */


@Slf4j
@Component
public class StreamHandlerExecutor {

    @Resource
    private  JsonMessageStreamHandler jsonMessageStreamHandler;

    /**
     * 创建流处理器并添加 对话流到数据库
     */
    public Flux<String> doExecute(Flux<String> originFlux, ChatHistoryService chatHistoryService, long appId, User loginUser, CodeGenTypeEnum codeGenTypeEnum) {
        return switch (codeGenTypeEnum) {
            case VUE_PROJECT -> jsonMessageStreamHandler.handle(originFlux, chatHistoryService, appId, loginUser);
            case HTML, MULTI_FILE -> SimpleTextStreamHandler.handle(originFlux, chatHistoryService, appId, loginUser);
        };
    }

}
