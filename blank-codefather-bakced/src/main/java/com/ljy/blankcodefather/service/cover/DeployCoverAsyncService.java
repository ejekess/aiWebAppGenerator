package com.ljy.blankcodefather.service.cover;

import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.config.ScreenshotProperties;
import com.ljy.blankcodefather.mapper.AppMapper;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.service.screenshot.WebScreenshotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 部署后的封面异步回填服务。
 * 失败只记日志，不影响部署主流程。
 *
 * 设计说明：
 * 1. 这个类单独拆出来，是为了让 @Async 通过 Spring 代理生效。
 *    如果把异步方法直接写在 AppServiceImpl 里再由自身调用，通常不会真正切到异步线程。
 * 2. 这里直接使用 AppMapper 更新 cover，而不是再依赖 AppService。
 *    这样可以避免 AppServiceImpl -> DeployCoverAsyncService -> AppServiceImpl 的循环依赖。
 */
@Slf4j
@Service
@RequiredArgsConstructor //自动生成“必要参数(final 修饰的字段@NonNull 修饰的字段)构造器”
public class DeployCoverAsyncService {

    private final WebScreenshotService webScreenshotService;

    private final CosCoverStorageService cosCoverStorageService;

    private final AppMapper appMapper;

    private final ScreenshotProperties screenshotProperties;

    // 这个方法不要在当前请求线程里执行，交给专门的封面线程池处理。
    // 这样 deployApp 可以先把部署地址返回给前端，封面稍后异步回填即可。
    @Async("coverGenerationExecutor")
    public void generateAndUpdateCover(Long appId, String deployKey, String codeGenType) {
        WebScreenshotService.ScreenshotResult screenshotResult = null;
        String captureUrl = buildCaptureUrl(appId, codeGenType);
        try {
            // 生成截图
            screenshotResult = webScreenshotService.generateScreenshot(captureUrl, deployKey);

            // 获得公网访问路径
            String coverUrl = cosCoverStorageService.uploadCover(screenshotResult.compressedImagePath(), appId, deployKey);

            App updateApp = new App();
            updateApp.setId(appId);
            updateApp.setCover(coverUrl);
            // 这里只更新封面字段，不重新走 AppService，避免把异步后置任务再绕回主业务服务形成依赖闭环。
            int updatedRows = appMapper.update(updateApp);
            if (updatedRows <= 0) {
                log.warn("封面回填失败，应用更新未生效 | appId: {}, deployKey: {}", appId, deployKey);
                return;
            }
            log.info("部署封面回填成功 | appId: {}, deployKey: {}, coverUrl: {}", appId, deployKey, coverUrl);
        } catch (Exception e) {
            // 封面只是部署后的增强能力，不应该因为截图或上传失败让部署结果回滚。
            log.error("部署封面异步生成失败 | appId: {}, deployKey: {}, captureUrl: {}", appId, deployKey, captureUrl, e);
        } finally {
            if (screenshotResult != null) {
                // 截图目录属于临时文件，任务结束后及时清理，避免 tmp 持续膨胀。
                webScreenshotService.cleanup(screenshotResult.taskDir());
            }
        }
    }

    /**
     * 封面截图优先走后端自己可访问的静态预览地址：
     * 1. 本地开发时不依赖外部 Nginx 或独立部署网关
     * 2. 地址稳定，部署完成后即可由当前服务自身访问
     */
    private String buildCaptureUrl(Long appId, String codeGenType) {
        String baseUrl = StrUtil.removeSuffix(StrUtil.blankToDefault(
                screenshotProperties.getBaseUrl(),
                "http://localhost:8123/api/static"
        ), "/");
        String projectDir = String.format("%s_%s", codeGenType, appId);
        if (CodeGenTypeEnum.VUE_PROJECT.getValue().equals(codeGenType)) {
            return String.format("%s/%s/dist/index.html", baseUrl, projectDir);
        }
        return String.format("%s/%s/", baseUrl, projectDir);
    }
}
