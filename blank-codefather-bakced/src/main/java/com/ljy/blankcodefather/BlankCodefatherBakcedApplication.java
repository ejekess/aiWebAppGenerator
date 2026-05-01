package com.ljy.blankcodefather;

import dev.langchain4j.community.store.embedding.redis.RedisEmbeddingStore;
import dev.langchain4j.community.store.embedding.redis.spring.RedisEmbeddingStoreAutoConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@SpringBootApplication(exclude = {RedisEmbeddingStoreAutoConfiguration.class})
@MapperScan("com.ljy.blankcodefather.mapper")
@EnableAspectJAutoProxy(exposeProxy = true)
@EnableAsync // 启用异步

public class BlankCodefatherBakcedApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlankCodefatherBakcedApplication.class, args);
    }

}
