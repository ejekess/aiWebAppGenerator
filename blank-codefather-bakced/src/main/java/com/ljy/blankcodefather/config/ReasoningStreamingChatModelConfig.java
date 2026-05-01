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

    /**
     * 推理模型,用于Vue_Project项目生成,带工具调用
     */

    @Bean
    public StreamingChatModel reasoningStreamingChatModel(){

        final  String modelName = "doubao-seed-2-0-mini-260215";
        final  int maxTokens = 20480;

        return OpenAiStreamingChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(modelName)
                .maxTokens(maxTokens)
                // 开启推理/思考内容返回，后端再把这些分片作为独立流事件透传给前端
                .returnThinking(true)
                .logRequests( true)
                .logResponses( true)
                .build();
    }
}
