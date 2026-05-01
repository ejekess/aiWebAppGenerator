package com.ljy.blankcodefather.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 腾讯云 COS 配置。
 * host 是外部可访问的文件访问域名，用于拼接最终封面 URL。
 */
@Data
@Component
@ConfigurationProperties(prefix = "cos.client")
public class CosClientProperties {

    private String host;

    private String secretId;

    private String secretKey;

    private String region;

    private String bucket;

    private String coverDir = "app-cover";
}
