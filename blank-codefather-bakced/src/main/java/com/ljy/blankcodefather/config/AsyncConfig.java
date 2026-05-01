package com.ljy.blankcodefather.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 轻量异步线程池：
 * 目前仅用于部署后的封面截图与上传，不把慢 IO 挂在主请求线程上。
 */
@Configuration
public class AsyncConfig {

    @Bean("coverGenerationExecutor")
    public Executor coverGenerationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 第一版只服务“部署后封面生成”这一类任务，线程数保持小而稳定即可。
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        // 短时间连续部署时，先让任务排队，避免一下子把浏览器截图任务全打满。
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("cover-generation-");
        executor.initialize();
        return executor;
    }
}
