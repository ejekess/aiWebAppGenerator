package com.ljy.blankcodefather.service.screenshot;

import cn.hutool.core.img.ImgUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.config.ScreenshotProperties;
import com.ljy.blankcodefather.constant.AppConstant;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import io.github.bonigarcia.wdm.WebDriverManager;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.stereotype.Service;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 网页截图服务。
 *
 * 与教程里的静态工具类不同，这里按“单次任务单次浏览器实例”处理，
 * 避免全局 WebDriver 带来的线程安全与资源释放问题。
 */
@Slf4j
@Service
public class WebScreenshotService {

    private static final int DEFAULT_WIDTH = 1600;
    private static final int DEFAULT_HEIGHT = 900;
    private static final float COMPRESSION_RATIO = 0.3f;
    private static final List<String> DEFAULT_WINDOWS_CHROME_PATHS = List.of(
            "C:/Program Files/Google/Chrome/Application/chrome.exe",
            "C:/Program Files (x86)/Google/Chrome/Application/chrome.exe"
    );
    private static final List<String> DEFAULT_WINDOWS_EDGE_PATHS = List.of(
            "C:/Program Files/Microsoft/Edge/Application/msedge.exe",
            "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"
    );

    private final ScreenshotProperties screenshotProperties;

    public WebScreenshotService(ScreenshotProperties screenshotProperties) {
        this.screenshotProperties = screenshotProperties;
    }

    /**
     * 生成压缩后的网页截图，并返回结果对象。
     */
    public ScreenshotResult generateScreenshot(String webUrl,String deployKey) {
        validateWebUrl(webUrl);

        String safeDeployKey = deployKey == null ? "unknown" : deployKey;
        long timestamp = System.currentTimeMillis();
        Path taskDir = buildTaskDir(safeDeployKey, timestamp);
        Path originalImagePath = taskDir.resolve("original.png");
        Path compressedImagePath = taskDir.resolve("compressed.jpg");

        WebDriver webDriver = null;
        try {
            Files.createDirectories(taskDir);
            BrowserType browserType = resolveBrowserType();
            log.info("本次截图使用浏览器: {}", browserType);
            webDriver = initWebDriver(browserType, DEFAULT_WIDTH, DEFAULT_HEIGHT);
            webDriver.get(webUrl);

            // 等待页面真正加载完成
            waitForPageLoad(webDriver);

            // 浏览器，给当前页面拍照，不要直接保存到硬盘，把照片的二进制内容先给我。
            byte[] imageBytes = ((TakesScreenshot) webDriver).getScreenshotAs(OutputType.BYTES);

            // 保存原始截图
            saveImage(originalImagePath, imageBytes);

            // 压缩图片
            compressImage(originalImagePath, compressedImagePath);

            log.info("网页截图生成成功 , deployKey: {}, image: {}",deployKey, compressedImagePath);
            return new ScreenshotResult(taskDir, compressedImagePath);
        } catch (Exception e) {
            cleanup(taskDir);
            log.error("生成网页截图失败 deployKey: {}, url: {}", deployKey, webUrl, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "生成网页截图失败");
        } finally {
            if (webDriver != null) {
                try {
                    webDriver.quit();
                } catch (Exception e) {
                    log.warn("释放浏览器驱动失败", e);
                }
            }
        }
    }

    public void cleanup(Path taskDir) {
        if (taskDir == null) {
            return;
        }
        try {
            FileUtil.del(taskDir.toFile());
        } catch (Exception e) {
            log.warn("清理截图临时目录失败: {}", taskDir, e);
        }
    }

    private void validateWebUrl(String webUrl) {
        if (webUrl == null || webUrl.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "网页地址不能为空");
        }
    }

    private Path buildTaskDir( String deployKey, long timestamp) {
        String dirName = String.format("%s_%s", deployKey, timestamp);
        return Path.of(AppConstant.CODE_SCREENSHOT_ROOT_DIR, dirName);
    }

    private WebDriver initWebDriver(BrowserType browserType, int width, int height) {
        return switch (browserType) {
            case CHROME -> initChromeDriver(width, height);
            case EDGE -> initEdgeDriver(width, height);
        };
    }

    /**
     * 初始化 Chrome 浏览器驱动。
     *
     * 这里用的是 ChromeDriver，而不是直接调用你本机安装的 Chrome。
     * 可以把它理解成：Chrome 浏览器是“被操作的浏览器”，ChromeDriver 是“让 Selenium 能遥控浏览器的桥梁程序”。
     */
    private WebDriver initChromeDriver(int width, int height) {
        try {
            prepareChromeDriver();

            ChromeOptions chromeOptions = new ChromeOptions();
            chromeOptions.addArguments("--headless=new");
            chromeOptions.addArguments("--disable-gpu");
            chromeOptions.addArguments("--no-sandbox");
            chromeOptions.addArguments("--disable-dev-shm-usage");
            chromeOptions.addArguments("--disable-extensions");
            chromeOptions.addArguments("--window-size=1600,900");
            chromeOptions.addArguments("--user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/127.0.0.0 Safari/537.36");
            chromeOptions.setBinary(resolveChromeBinaryPath());

            WebDriver webDriver = new ChromeDriver(chromeOptions);
            webDriver.manage().window().setSize(new Dimension(width, height));
            webDriver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));
            webDriver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));
            return webDriver;
        } catch (Exception e) {
            log.error("初始化 Chrome 浏览器驱动失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                    "初始化 Chrome 浏览器驱动失败，请检查本机是否已安装 Chrome 浏览器，并在 application-local.yml 中配置 app.screenshot.chrome-driver-path / app.screenshot.chrome-binary-path");
        }
    }

    /**
     * 初始化 Edge 浏览器驱动。
     */
    private WebDriver initEdgeDriver(int width, int height) {
        try {
            prepareEdgeDriver();

            EdgeOptions edgeOptions = new EdgeOptions();
            edgeOptions.addArguments("--headless=new");
            edgeOptions.addArguments("--disable-gpu");
            edgeOptions.addArguments("--no-sandbox");
            edgeOptions.addArguments("--disable-dev-shm-usage");
            edgeOptions.addArguments("--disable-extensions");
            edgeOptions.addArguments("--window-size=1600,900");
            edgeOptions.addArguments("--user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/127.0.0.0 Safari/537.36 Edg/127.0.0.0");
            edgeOptions.setBinary(resolveEdgeBinaryPath());

            WebDriver webDriver = new EdgeDriver(edgeOptions);
            webDriver.manage().window().setSize(new Dimension(width, height));
            webDriver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));
            webDriver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));
            return webDriver;
        } catch (Exception e) {
            log.error("初始化 Edge 浏览器驱动失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                    "初始化 Edge 浏览器驱动失败，请检查本机是否已安装 Edge 浏览器，并在 application-local.yml 中配置 app.screenshot.edge-driver-path / app.screenshot.edge-binary-path");
        }
    }

    /**
     * auto 模式下优先 Chrome，没有时自动回退到 Edge。
     */
    private BrowserType resolveBrowserType() {
        String browserType = StrUtil.blankToDefault(screenshotProperties.getBrowserType(), "auto");
        if ("chrome".equalsIgnoreCase(browserType)) {
            return BrowserType.CHROME;
        }
        if ("edge".equalsIgnoreCase(browserType)) {
            return BrowserType.EDGE;
        }
        if (!"auto".equalsIgnoreCase(browserType)) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "不支持的截图浏览器类型: " + browserType);
        }

        if (findChromeBinaryPath() != null) {
            return BrowserType.CHROME;
        }
        if (findEdgeBinaryPath() != null) {
            return BrowserType.EDGE;
        }
        throw new BusinessException(
                ErrorCode.SYSTEM_ERROR,
                "未找到可用的 Chrome 或 Edge 浏览器，请先安装浏览器，或在 application-local.yml 中配置对应的 *-binary-path"
        );
    }

    /**
     * 优先使用本地显式配置的驱动路径。
     * 在某些受限网络环境下，WebDriverManager 无法联网自动下载驱动，
     * 这时就需要手动准备一个本地 chromedriver.exe 并把路径配进来。
     */
    private void prepareChromeDriver() {
        String chromeDriverPath = screenshotProperties.getChromeDriverPath();
        if (StrUtil.isNotBlank(chromeDriverPath)) {
            File chromeDriverFile = FileUtil.file(chromeDriverPath);
            if (!chromeDriverFile.exists() || !chromeDriverFile.isFile()) {
                throw new BusinessException(ErrorCode.PARAM_ERROR, "配置的 ChromeDriver 路径不存在: " + chromeDriverPath);
            }
            System.setProperty("webdriver.chrome.driver", chromeDriverFile.getAbsolutePath());
            log.info("使用本地 ChromeDriver: {}", chromeDriverFile.getAbsolutePath());
            return;
        }

        // 没有显式配置本地驱动时，才尝试自动下载。
        // 这里把“自定义仓库地址 / 通用镜像 / 默认官方源”按优先级串起来，
        // 方便在中国网络环境下通过配置切换，而不用反复改代码。
        WebDriverManager driverManager = WebDriverManager.chromedriver();
        String chromeDriverVersion = screenshotProperties.getChromeDriverVersion();
        if (StrUtil.isNotBlank(chromeDriverVersion)) {
            driverManager.driverVersion(chromeDriverVersion);
            log.info("使用显式配置的 ChromeDriver 版本: {}", chromeDriverVersion);
        }

        String chromeDriverRepositoryUrl = screenshotProperties.getChromeDriverRepositoryUrl();
        if (StrUtil.isNotBlank(chromeDriverRepositoryUrl)) {
            try {
                driverManager.driverRepositoryUrl(URI.create(chromeDriverRepositoryUrl).toURL());
                log.info("使用自定义 ChromeDriver 仓库地址: {}", chromeDriverRepositoryUrl);
            } catch (IllegalArgumentException | MalformedURLException e) {
                throw new BusinessException(ErrorCode.PARAM_ERROR, "配置的 ChromeDriver 镜像地址格式错误: " + chromeDriverRepositoryUrl);
            }
        } else if (screenshotProperties.isChromeDriverUseMirror()) {
            driverManager.useMirror();
            log.info("启用 WebDriverManager 镜像模式下载 ChromeDriver");
        }

        driverManager.setup();
    }

    /**
     * Edge 当前不使用 useMirror 开关。
     * 如果网络受限，优先配置本地 edge-driver-path，其次再配 edge-driver-repository-url。
     */
    private void prepareEdgeDriver() {
        String edgeDriverPath = screenshotProperties.getEdgeDriverPath();
        if (StrUtil.isNotBlank(edgeDriverPath)) {
            File edgeDriverFile = FileUtil.file(edgeDriverPath);
            if (!edgeDriverFile.exists() || !edgeDriverFile.isFile()) {
                throw new BusinessException(ErrorCode.PARAM_ERROR, "配置的 EdgeDriver 路径不存在: " + edgeDriverPath);
            }
            System.setProperty("webdriver.edge.driver", edgeDriverFile.getAbsolutePath());
            log.info("使用本地 EdgeDriver: {}", edgeDriverFile.getAbsolutePath());
            return;
        }

        WebDriverManager driverManager = WebDriverManager.edgedriver();
        String edgeDriverVersion = screenshotProperties.getEdgeDriverVersion();
        if (StrUtil.isNotBlank(edgeDriverVersion)) {
            driverManager.driverVersion(edgeDriverVersion);
            log.info("使用显式配置的 EdgeDriver 版本: {}", edgeDriverVersion);
        }

        String edgeDriverRepositoryUrl = screenshotProperties.getEdgeDriverRepositoryUrl();
        if (StrUtil.isNotBlank(edgeDriverRepositoryUrl)) {
            try {
                driverManager.driverRepositoryUrl(URI.create(edgeDriverRepositoryUrl).toURL());
                log.info("使用自定义 EdgeDriver 仓库地址: {}", edgeDriverRepositoryUrl);
            } catch (IllegalArgumentException | MalformedURLException e) {
                throw new BusinessException(ErrorCode.PARAM_ERROR, "配置的 EdgeDriver 镜像地址格式错误: " + edgeDriverRepositoryUrl);
            }
        }

        driverManager.setup();
    }

    private void saveImage(Path imagePath, byte[] imageBytes) {
        try {
            FileUtil.writeBytes(imageBytes, imagePath.toString());
        } catch (Exception e) {
            log.error("保存截图失败: {}", imagePath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "保存截图失败");
        }
    }

    private void compressImage(Path originalImagePath, Path compressedImagePath) {
        try {
            ImgUtil.compress(
                    FileUtil.file(originalImagePath.toString()),
                    FileUtil.file(compressedImagePath.toString()),
                    COMPRESSION_RATIO
            );
        } catch (Exception e) {
            log.error("压缩截图失败: {} -> {}", originalImagePath, compressedImagePath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "压缩截图失败");
        }
    }

    private String resolveChromeBinaryPath() {
        String chromeBinaryPath = screenshotProperties.getChromeBinaryPath();
        if (StrUtil.isNotBlank(chromeBinaryPath)) {
            File chromeBinaryFile = FileUtil.file(chromeBinaryPath);
            if (!chromeBinaryFile.exists() || !chromeBinaryFile.isFile()) {
                throw new BusinessException(ErrorCode.PARAM_ERROR, "配置的 Chrome 浏览器路径不存在: " + chromeBinaryPath);
            }
            log.info("使用显式配置的 Chrome 浏览器: {}", chromeBinaryFile.getAbsolutePath());
            return chromeBinaryFile.getAbsolutePath();
        }

        String detectedChromeBinaryPath = findChromeBinaryPath();
        if (detectedChromeBinaryPath != null) {
            log.info("自动探测到 Chrome 浏览器: {}", detectedChromeBinaryPath);
            return detectedChromeBinaryPath;
        }

        throw new BusinessException(
                ErrorCode.SYSTEM_ERROR,
                "未找到 Chrome 浏览器可执行文件，请先安装 Chrome，或在 application-local.yml 中配置 app.screenshot.chrome-binary-path"
        );
    }

    private String resolveEdgeBinaryPath() {
        String edgeBinaryPath = screenshotProperties.getEdgeBinaryPath();
        if (StrUtil.isNotBlank(edgeBinaryPath)) {
            File edgeBinaryFile = FileUtil.file(edgeBinaryPath);
            if (!edgeBinaryFile.exists() || !edgeBinaryFile.isFile()) {
                throw new BusinessException(ErrorCode.PARAM_ERROR, "配置的 Edge 浏览器路径不存在: " + edgeBinaryPath);
            }
            log.info("使用显式配置的 Edge 浏览器: {}", edgeBinaryFile.getAbsolutePath());
            return edgeBinaryFile.getAbsolutePath();
        }

        String detectedEdgeBinaryPath = findEdgeBinaryPath();
        if (detectedEdgeBinaryPath != null) {
            log.info("自动探测到 Edge 浏览器: {}", detectedEdgeBinaryPath);
            return detectedEdgeBinaryPath;
        }

        throw new BusinessException(
                ErrorCode.SYSTEM_ERROR,
                "未找到 Edge 浏览器可执行文件，请先安装 Edge，或在 application-local.yml 中配置 app.screenshot.edge-binary-path"
        );
    }

    private String findChromeBinaryPath() {
        List<String> candidatePaths = new ArrayList<>(DEFAULT_WINDOWS_CHROME_PATHS);
        String localAppData = System.getenv("LOCALAPPDATA");
        if (StrUtil.isNotBlank(localAppData)) {
            candidatePaths.add(localAppData + "/Google/Chrome/Application/chrome.exe");
        }
        return findExistingBinaryPath(candidatePaths);
    }

    private String findEdgeBinaryPath() {
        List<String> candidatePaths = new ArrayList<>(DEFAULT_WINDOWS_EDGE_PATHS);
        String localAppData = System.getenv("LOCALAPPDATA");
        if (StrUtil.isNotBlank(localAppData)) {
            candidatePaths.add(localAppData + "/Microsoft/Edge/Application/msedge.exe");
        }
        return findExistingBinaryPath(candidatePaths);
    }

    private String findExistingBinaryPath(List<String> candidatePaths) {
        for (String candidatePath : candidatePaths) {
            File browserBinaryFile = FileUtil.file(candidatePath);
            if (browserBinaryFile.exists() && browserBinaryFile.isFile()) {
                return browserBinaryFile.getAbsolutePath();
            }
        }
        return null;
    }

    /**
     * 页面 readyState 变为 complete 后，再额外等待一小段时间，
     * 尽量把异步渲染和图片加载也纳入截图。
     */
    private void waitForPageLoad(WebDriver webDriver) {
        try {
            // 等浏览器告诉我们页面基础加载完成
            WebDriverWait wait = new WebDriverWait(webDriver, Duration.ofSeconds(15));
            wait.until(driver ->
                    "complete".equals(((JavascriptExecutor) driver).executeScript("return document.readyState"))
            );
            Thread.sleep(2000);
        } catch (Exception e) {
            log.warn("等待页面加载完成失败，继续执行截图", e);
        }
    }

    public record ScreenshotResult(Path taskDir, Path compressedImagePath) {
    }

    private enum BrowserType {
        CHROME,
        EDGE
    }
}
