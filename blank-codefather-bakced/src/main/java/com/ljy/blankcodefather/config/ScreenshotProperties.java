package com.ljy.blankcodefather.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 网页截图相关配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.screenshot")
public class ScreenshotProperties {

    /**
     * 截图浏览器类型。
     * 可选值：auto / chrome / edge
     * 默认 auto，表示优先使用 Chrome，没有时自动回退到 Edge。
     */
    private String browserType = "auto";

    /**
     * 后端可直接访问的预览基础地址。
     * 默认走本服务自己的 /api/static 预览能力，避免依赖外部部署网关。
     */
    private String baseUrl = "http://localhost:8123/api/static";

    /**
     * 本地 ChromeDriver 可执行文件路径。
     * 当运行环境无法自动下载驱动时，建议手动配置这个路径。
     */
    private String chromeDriverPath;

    /**
     * 本地 Chrome 浏览器可执行文件路径。
     * 如果 Chrome 没装在默认位置，或者服务器是绿色版浏览器，可以显式指定。
     */
    private String chromeBinaryPath;

    /**
     * 是否启用 WebDriverManager 自带的镜像能力。
     * 适合中国网络环境下，官方源偶发超时但无需精确指定镜像地址的场景。
     */
    private boolean chromeDriverUseMirror;

    /**
     * 自定义 ChromeDriver 仓库地址。
     * 如果你们已经确认了可用的国内镜像地址，可以直接填这里，优先级高于 useMirror。
     */
    private String chromeDriverRepositoryUrl;

    /**
     * 可选：固定 ChromeDriver 版本。
     * 当自动匹配版本不稳定时，可以手动锁定一个已验证通过的版本。
     */
    private String chromeDriverVersion;

    /**
     * 本地 EdgeDriver 可执行文件路径。
     * 当运行环境无法自动下载 EdgeDriver 时，建议手动配置这个路径。
     */
    private String edgeDriverPath;

    /**
     * 本地 Edge 浏览器可执行文件路径。
     * 如果 Edge 没装在默认位置，或者服务器是绿色版浏览器，可以显式指定。
     */
    private String edgeBinaryPath;

    /**
     * 自定义 EdgeDriver 仓库地址。
     * 主要用于网络受限环境下的手工镜像配置。
     */
    private String edgeDriverRepositoryUrl;

    /**
     * 可选：固定 EdgeDriver 版本。
     * 当自动匹配版本不稳定时，可以手动锁定一个已验证通过的版本。
     */
    private String edgeDriverVersion;
}
