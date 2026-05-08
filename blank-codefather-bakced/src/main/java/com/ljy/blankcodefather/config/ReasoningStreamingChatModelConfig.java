package com.ljy.blankcodefather.config;


import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "langchain4j.open-ai.streaming-chat-model")
@Data
public class ReasoningStreamingChatModelConfig {

    private  String baseUrl;
    private  String apiKey;
    private String modelName;
    private Integer maxTokens;
    private Boolean logRequests;
    private Boolean logResponses;
    private Boolean returnThinking;
    private Boolean sendThinking;
    private String thinkingFieldName;

    /**
     * 推理模型,用于Vue_Project项目生成,带工具调用
     */

    @Bean
    public StreamingChatModel reasoningStreamingChatModel(){
        String configuredModelName = (modelName == null || modelName.isBlank()) ? "gpt-4o-mini" : modelName;
        int configuredMaxTokens = maxTokens == null ? 8192 : maxTokens;
        boolean configuredLogRequests = logRequests == null || logRequests;
        boolean configuredLogResponses = logResponses == null || logResponses;
        boolean configuredReturnThinking = returnThinking == null || returnThinking;
        boolean configuredSendThinking = sendThinking != null && sendThinking;
        String configuredThinkingFieldName =
                (thinkingFieldName == null || thinkingFieldName.isBlank()) ? "reasoning_content" : thinkingFieldName;

        return OpenAiStreamingChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(configuredModelName)
                .maxTokens(configuredMaxTokens)
                .returnThinking(configuredReturnThinking)
                .sendThinking(configuredSendThinking, configuredThinkingFieldName)
                .logRequests(configuredLogRequests)
                .logResponses(configuredLogResponses)
                .build();
    }
}
