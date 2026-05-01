package com.ljy.blankcodefather.ai;


import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.ai.tools.FileWriteTool;
import com.ljy.blankcodefather.ai.tools.VisualEditTool;
import com.ljy.blankcodefather.config.RedisChatMemoryStoreConfig;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.service.ChatHistoryService;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
/**
 * ai通过Cache key区分不同的缓存实例: 生成和编辑分开，否则编辑和生成拿到的实例如果是同一个的话，里面的tool工具定义会被混淆
 *
 * ai通过chatMemory的id-appId去redis拿到对应的缓存记忆，这里面同一个生成和编辑只通过appid拿到，所以依旧是同一个历史对话
 */
@Slf4j
@Configuration
public class AiCodeGeneratorServiceFactory {
    @Resource
    private ChatModel chatModel;

    @Resource
    @Qualifier("openAiStreamingChatModel")
    private StreamingChatModel openAistreamingChatModel;

    @Resource
    @Qualifier("reasoningStreamingChatModel")
    private StreamingChatModel reasoningStreamingChatModel;
    @Resource
    private ChatMemoryStore redisChatMemoryStore;


    @Resource
    private ChatHistoryService chatHistoryService;

    @Resource
    private FileWriteTool fileWriteTool;

    @Resource
    private VisualEditTool visualEditTool;


    private  final  int MAX_MESSAGES = 20;

    /**
     * ai服务缓存实例:一个 appId = 一个代码生成ai
     * 缓存策略:
     * 最大缓存1000个实例:AiCodeGeneratorService
     * 写入后30分钟过期
     * 访问后10分钟过期
     */
    private final Cache<String, AiCodeGeneratorService> serviceCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofMinutes(30))
            .expireAfterAccess(Duration.ofMinutes(10))
            .removalListener((key, value, cause) -> {
                log.debug("ai服务缓存实例被移除,appId:{},原因:{}", key, cause);
            })
            .build();

    private final Cache<String, AiCodeGeneratorService> visualEditServiceCache = Caffeine.newBuilder()
            .maximumSize(200)
            .expireAfterWrite(Duration.ofMinutes(15))
            .expireAfterAccess(Duration.ofMinutes(5))
            .removalListener((key, value, cause) -> {
                log.debug("可视化编辑ai服务缓存实例被移除,appId:{},原因:{}", key, cause);
            })
            .build();


    //从本地缓存查找已创建的 AI 服务实例
    public AiCodeGeneratorService getAiCodeGeneratorService(long appId, CodeGenTypeEnum codeGenType) {
        String cacheKey = buildCacheKey(appId, codeGenType);
        return serviceCache.get(cacheKey , key -> createAiCodeGeneratorService(appId, codeGenType));
    }

    public AiCodeGeneratorService getAiCodeGeneratorService(long appId) {

        return getAiCodeGeneratorService(appId, CodeGenTypeEnum.HTML);
    }

    private String buildCacheKey(long appId, CodeGenTypeEnum codeGenType) {
        return appId + "_" + codeGenType.getValue();
    }

    /**
     * 根据appId获取对应的AiCodeGeneratorService
     * @param appId
     * @return
     */
    public AiCodeGeneratorService createAiCodeGeneratorService(long appId) {
        log.info("创建ai服务实例,appId:{}", appId);
        /**
         * 根据appId获取对应的MemoryStore
         */
        MessageWindowChatMemory memoryStore = MessageWindowChatMemory
                .builder()
                .id(appId)
                .chatMemoryStore(redisChatMemoryStore)
                .maxMessages(MAX_MESSAGES)
                .build();


        // 数据库加载历史消息
        chatHistoryService.loadHistoryMessageToChatMemory(appId, memoryStore, MAX_MESSAGES);
        return AiServices.builder(AiCodeGeneratorService.class)
                .chatModel(chatModel)
                .streamingChatModel(openAistreamingChatModel)
                .chatMemory(memoryStore)
                .build();
    }

    public AiCodeGeneratorService createAiCodeGeneratorService(long appId, CodeGenTypeEnum codeGenType) {
        log.info("创建ai服务实例, appId:{}, codeGenType:{}", appId, codeGenType == null ? null : codeGenType.getValue());
        /**
         * 根据appId获取对应的MemoryStore
         */
        MessageWindowChatMemory chatMemoryStore = MessageWindowChatMemory
                .builder()
                .id(appId)
                .chatMemoryStore(redisChatMemoryStore)
                .maxMessages(MAX_MESSAGES)
                .build();


        // 数据库加载历史消息
        chatHistoryService.loadHistoryMessageToChatMemory(appId, chatMemoryStore, MAX_MESSAGES);
        return switch(codeGenType){

            // VUE项目模式使用
            case VUE_PROJECT -> AiServices.builder(AiCodeGeneratorService.class)
                    .streamingChatModel(reasoningStreamingChatModel)
                    .chatMemoryProvider(memoryId -> {
                        log.info("ChatMemoryProvider 取用, appId:{}, codeGenType:{}, memoryId:{}",
                                appId, codeGenType == null ? null : codeGenType.getValue(), memoryId);
                        return chatMemoryStore;
                    })
                    .tools(fileWriteTool)
                    // 幻觉处理策略
                    .hallucinatedToolNameStrategy(toolExecutionRequest -> ToolExecutionResultMessage.from(
                            toolExecutionRequest, "Error: there is no tool called " + toolExecutionRequest.name()
                    ))
                    .build();

            // HTML 和多文件生成使用默认模型
            case HTML, MULTI_FILE -> AiServices.builder(AiCodeGeneratorService.class)
                    .chatModel(chatModel)
                    .streamingChatModel(openAistreamingChatModel)
                    .chatMemory(chatMemoryStore)
                    .build();

            default -> throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                    "不支持的代码生成类型: " + codeGenType.getValue());
        };
    }

    @Bean
    public AiCodeGeneratorService aiCodeGeneratorService() {
        return getAiCodeGeneratorService(0L);
    }

    public AiCodeGeneratorService getVisualEditAiService(long appId, CodeGenTypeEnum codeGenType) {
        String cacheKey = "visual_" + appId + "_" + (codeGenType == null ? "" : codeGenType.getValue());
        return visualEditServiceCache.get(cacheKey, key -> createVisualEditAiService(appId, codeGenType));
    }

    private AiCodeGeneratorService createVisualEditAiService(long appId, CodeGenTypeEnum codeGenType) {
        log.info("创建可视化编辑ai服务实例, appId:{}, codeGenType:{}", appId, codeGenType == null ? null : codeGenType.getValue());

        MessageWindowChatMemory chatMemory = MessageWindowChatMemory
                .builder()
                .id(appId)
                .chatMemoryStore(redisChatMemoryStore)
                .maxMessages(MAX_MESSAGES)
                .build();

        chatHistoryService.loadHistoryMessageToChatMemory(appId, chatMemory, MAX_MESSAGES);

        StreamingChatModel streamingModel = codeGenType == CodeGenTypeEnum.VUE_PROJECT
                ? reasoningStreamingChatModel
                : openAistreamingChatModel;

        return AiServices.builder(AiCodeGeneratorService.class)
                .streamingChatModel(streamingModel)
                .chatMemoryProvider(memoryId -> {
                    log.info("VisualEdit ChatMemoryProvider 取用, appId:{}, memoryId:{}", appId, memoryId);
                    return chatMemory;
                })
                .tools(visualEditTool)
                .hallucinatedToolNameStrategy(toolExecutionRequest -> ToolExecutionResultMessage.from(
                        toolExecutionRequest, "Error: there is no tool called " + toolExecutionRequest.name()
                ))
                .build();
    }

}
