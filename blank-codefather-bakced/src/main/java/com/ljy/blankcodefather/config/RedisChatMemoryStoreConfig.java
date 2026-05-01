package com.ljy.blankcodefather.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Configuration
@ConfigurationProperties(prefix = "spring.data.redis")
@Data
@Slf4j
public class RedisChatMemoryStoreConfig {
    private String host;
    private int port;
    private String password;

    /**
     * 缓存的过期时间，单位秒，减少内存占用
     */
    private long ttl = 3600;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Bean
    public ChatMemoryStore redisChatMemoryStore() {
        return new ChatMemoryStore() {
            @Override
            public List<ChatMessage> getMessages(Object memoryId) {
                String key = "chat:memory:" + memoryId;
                String json = stringRedisTemplate.opsForValue().get(key);
                if (json == null || json.isEmpty()) {
                    return new ArrayList<>();
                }
                try {
                    return ChatMessageDeserializer.messagesFromJson(json);
                } catch (Exception e) {
                    log.error("Failed to deserialize chat messages for memoryId: {}", memoryId, e);
                    return new ArrayList<>();
                }
            }

            @Override
            public void updateMessages(Object memoryId, List<ChatMessage> messages) {
                String key = "chat:memory:" + memoryId;
                try {
                    String json = ChatMessageSerializer.messagesToJson(messages);
                    stringRedisTemplate.opsForValue().set(key, json, ttl, TimeUnit.SECONDS);
                } catch (Exception e) {
                    log.error("Failed to serialize chat messages for memoryId: {}", memoryId, e);
                }
            }

            @Override
            public void deleteMessages(Object memoryId) {
                String key = "chat:memory:" + memoryId;
                stringRedisTemplate.delete(key);
            }
        };
    }
}

