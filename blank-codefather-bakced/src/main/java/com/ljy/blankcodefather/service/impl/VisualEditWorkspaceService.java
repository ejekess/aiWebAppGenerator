package com.ljy.blankcodefather.service.impl;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.ai.model.core.builder.VueProjectBuilder;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.constant.AppConstant;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditContext;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditResult;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 可视化编辑工作区。
 * 这里直接维护会话状态，避免再拆一层 SessionManager / Result 包装类。
 */
@Service
public class VisualEditWorkspaceService {

    public static final String FILE_PATH_MARKER = "FILE_PATH:";
    public static final String FILE_CONTENT_MARKER = "FILE_CONTENT:";
    private static final int DEFAULT_VUE_READ_LIMIT = 12;

    @Resource
    private VueProjectBuilder vueProjectBuilder;

    private final Map<Long, SessionState> sessionMap = new ConcurrentHashMap<>();

    public void openSession(Long appId, CodeGenTypeEnum codeGenType, VisualEditContext context) {
        Path projectRoot = Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, codeGenType.getValue() + "_" + appId)
                .toAbsolutePath()
                .normalize(); // 路径规范、消除./和../ ，防止目录穿越攻击
        if (!Files.exists(projectRoot) || !Files.isDirectory(projectRoot)) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "应用代码不存在，请先生成代码");
        }

        LinkedHashMap<String, Path> writableFiles = switch (codeGenType) {
            case HTML -> orderedFileMap(projectRoot, List.of("index.html"));
            case MULTI_FILE -> orderedFileMap(projectRoot, List.of("index.html", "style.css", "script.js"));
            case VUE_PROJECT -> loadVueWritableFiles(projectRoot, context); // 寻找编辑组件所在的源文件
        };


        if (writableFiles.isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到可编辑文件");
        }

        sessionMap.put(appId, new SessionState(appId, projectRoot, codeGenType, context, writableFiles));
    }

    public void closeSession(Long appId) {
        if (appId != null) {
            sessionMap.remove(appId);
        }
    }

    public String getSelectedElementContext(Long appId) {
        SessionState session = getRequiredSession(appId);
        VisualEditContext context = session.context;
        return """
                【页面片段上下文】
                应用类型: %s
                选中元素标签: %s
                选中元素文本: %s
                CSS选择器: %s
                DOM路径: %s
                元素HTML: %s
                容器选择器: %s
                容器摘要: %s
                页面路径: %s
                优先源码文件: %s

                【允许修改的文件】
                %s

                【工具约束】
                1. 只能修改以上白名单文件
                2. applyEditedFiles 必须传完整文件内容
                3. refreshPreview 最多调用两次
                4. 第二次刷新仍失败时必须调用 rollbackLastUpdate
                """.formatted(
                session.codeGenType.getValue(),
                StrUtil.blankToDefault(context.getElementTag(), "-"),
                StrUtil.blankToDefault(context.getElementText(), "-"),
                StrUtil.blankToDefault(context.getCssSelector(), "-"),
                StrUtil.blankToDefault(context.getDomPath(), "-"),
                StrUtil.blankToDefault(context.getOuterHtml(), "-"),
                StrUtil.blankToDefault(context.getContainerSelector(), "-"),
                StrUtil.blankToDefault(context.getContainerTextSummary(), "-"),
                StrUtil.blankToDefault(context.getPagePath(), "-"),
                StrUtil.blankToDefault(context.getSourceFilePath(), "-"),
                session.writableFiles.keySet().stream().map(path -> "- " + path).collect(Collectors.joining("\n"))
        ).trim();
    }

    public String readEditableFiles(Long appId, String relativePathsSpec) {
        SessionState session = getRequiredSession(appId);
        List<String> relativePaths = resolveReadablePaths(session, relativePathsSpec);
        StringBuilder result = new StringBuilder();
        relativePaths.forEach(relativePath -> {
            Path path = session.writableFiles.get(relativePath);
            if (path != null) {
                result.append(FILE_PATH_MARKER).append(" ").append(relativePath).append("\n")
                        .append(FILE_CONTENT_MARKER).append("\n")
                        .append(readFile(path))
                        .append("\n<<<END_FILE>>>\n");
            }
        });
        if (result.isEmpty()) {
            return "ERROR: 未读取到任何白名单文件";
        }
        return result.toString().trim();
    }

    public String applyEditedFiles(Long appId, String fileBlocks) {
        SessionState session = getRequiredSession(appId);
        if (session.rolledBack) {
            return "ERROR: 当前会话已回滚，不能继续写入文件";
        }
        session.applyAttempts++;
        if (session.applyAttempts > 2) {
            return "ERROR: 最多只允许 2 次文件写入尝试，请读取错误后修复或直接回滚";
        }

        LinkedHashMap<String, String> editedFiles = parseEditedFiles(fileBlocks);
        if (editedFiles.isEmpty()) {
            return "ERROR: 没有解析到合法文件块，请严格使用 FILE_PATH / FILE_CONTENT 格式";
        }

        for (String relativePath : editedFiles.keySet()) {
            if (!session.writableFiles.containsKey(relativePath)) {
                return "ERROR: 禁止修改白名单外文件: " + relativePath;
            }
        }

        editedFiles.forEach((relativePath, content) -> {
            Path targetPath = session.writableFiles.get(relativePath);
            session.originalSnapshots.computeIfAbsent(relativePath, key -> readFile(targetPath));
            writeFile(targetPath, content);
            session.editedFilePaths.add(relativePath);
        });
        session.lastPreviewError = "";
        session.lastRefreshSuccess = null;
        return "SUCCESS: 已写入文件 -> " + String.join(", ", editedFiles.keySet());
    }

    public String refreshPreview(Long appId) {
        SessionState session = getRequiredSession(appId);
        if (session.rolledBack) {
            return "ERROR: 当前会话已回滚，不能继续刷新预览";
        }
        session.refreshAttempts++;
        if (session.refreshAttempts > 2) {
            return "ERROR: 最多只允许 2 次预览刷新，请结合 getPreviewErrors 后回滚";
        }
        RefreshResult refreshResult = refreshPreviewInternal(session);
        return refreshResult.success ? refreshResult.message : "ERROR: " + refreshResult.message;
    }

    public String getPreviewErrors(Long appId) {
        SessionState session = getRequiredSession(appId);
        if (StrUtil.isBlank(session.lastPreviewError)) {
            return "当前没有可用的预览错误信息";
        }
        return session.lastPreviewError;
    }

    public String rollbackLastUpdate(Long appId) {
        return rollbackInternal(getRequiredSession(appId));
    }

    public VisualEditResult buildFinalMeta(Long appId) {
        SessionState session = getRequiredSession(appId);
        List<String> editedFiles = new ArrayList<>(session.editedFilePaths);

        // Vue 项目：若未刷新过，自动补一次构建；构建失败则回滚
        if (session.codeGenType == CodeGenTypeEnum.VUE_PROJECT
                && !Boolean.TRUE.equals(session.lastRefreshSuccess)
                && !session.rolledBack) {
            if (session.refreshAttempts == 0) {
                RefreshResult refreshResult = refreshPreviewInternal(session);
                if (!refreshResult.success) {
                    rollbackInternal(session);
                }
            } else {
                rollbackInternal(session);
            }
        }

        VisualEditResult result = new VisualEditResult();
        result.setEditedFilePaths(session.rolledBack ? List.of() : editedFiles);
        result.setSuccess(!session.rolledBack && !editedFiles.isEmpty());

        if (editedFiles.isEmpty()) {
            result.setStatus("failed");
            result.setSummary("AI 未执行任何文件修改");
            return result;
        }

        if (session.rolledBack) {
            result.setStatus("rolled_back");
            result.setSummary("页面修改失败，已回滚原文件。" + StrUtil.blankToDefault(session.lastPreviewError, "请查看 AI 最终说明"));
            return result;
        }

        result.setStatus("success");
        result.setSummary("已更新文件：" + String.join("、", editedFiles));
        return result;
    }


    private SessionState getRequiredSession(Long appId) {
        SessionState session = sessionMap.get(appId);
        if (session == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "可视化编辑会话不存在或已结束");
        }
        return session;
    }

    private RefreshResult refreshPreviewInternal(SessionState session) {
        if (session.codeGenType != CodeGenTypeEnum.VUE_PROJECT) {
            session.lastPreviewError = "";
            session.lastRefreshSuccess = true;
            return new RefreshResult(true, "静态页面无需构建，预览可直接刷新");
        }
        VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectDetailed(session.projectRoot.toString());
        session.lastRefreshSuccess = buildResult.success();
        session.lastPreviewError = buildResult.success() ? "" : buildResult.output();
        return new RefreshResult(buildResult.success(), buildResult.success() ? "Vue 项目构建成功，预览已刷新" : StrUtil.blankToDefault(buildResult.output(), "Vue 项目构建失败"));
    }

    private String rollbackInternal(SessionState session) {
        if (session.originalSnapshots.isEmpty()) {
            session.rolledBack = true;
            return "SUCCESS: 没有需要回滚的文件";
        }
        session.originalSnapshots.forEach((relativePath, content) -> {
            Path targetPath = session.writableFiles.get(relativePath);
            if (targetPath != null) {
                writeFile(targetPath, content);
            }
        });
        session.rolledBack = true;
        if (session.codeGenType == CodeGenTypeEnum.VUE_PROJECT) {
            VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectDetailed(session.projectRoot.toString());
            if (!buildResult.success() && StrUtil.isBlank(session.lastPreviewError)) {
                session.lastPreviewError = buildResult.output();
            }
        }
        return "SUCCESS: 已回滚文件 -> " + String.join(", ", session.originalSnapshots.keySet());
    }

    private List<String> resolveReadablePaths(SessionState session, String relativePathsSpec) {
        String normalizedSpec = StrUtil.blankToDefault(relativePathsSpec, "*").trim();
        if ("*".equals(normalizedSpec)) {
            if (session.codeGenType != CodeGenTypeEnum.VUE_PROJECT) {
                return new ArrayList<>(session.writableFiles.keySet());
            }
            return session.writableFiles.keySet().stream().limit(DEFAULT_VUE_READ_LIMIT).collect(Collectors.toCollection(ArrayList::new));
        }
        return Stream.of(normalizedSpec.split("[,\\n]"))
                .map(this::normalizeRelativePath)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .filter(session.writableFiles::containsKey)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private LinkedHashMap<String, Path> orderedFileMap(Path projectRoot, List<String> relativePaths) {
        LinkedHashMap<String, Path> fileMap = new LinkedHashMap<>();
        for (String relativePath : relativePaths) {
            Path resolvedPath = projectRoot.resolve(relativePath).normalize();
            if (!resolvedPath.startsWith(projectRoot)) {
                continue;
            }
            if (Files.exists(resolvedPath) && Files.isRegularFile(resolvedPath)) {
                fileMap.put(relativePath, resolvedPath);
            }
        }
        return fileMap;
    }

    /**
     *前端映射到的编辑组件的"优先源码文件"加入可编辑白名单
     * context存在精准定位信息
     * @param projectRoot
     * @param context
     * @return
     */
    private LinkedHashMap<String, Path> loadVueWritableFiles(Path projectRoot, VisualEditContext context) {

        // 可编辑文件白名单
        LinkedHashMap<String, Path>  toEditFile = new LinkedHashMap<>();
        String preferredSourceFilePath = normalizeRelativePath(context.getSourceFilePath());

        if (StrUtil.isNotBlank(preferredSourceFilePath)) {
            Path preferredFile = projectRoot.resolve(preferredSourceFilePath).normalize();
            if (preferredFile.startsWith(projectRoot) && Files.exists(preferredFile) && Files.isRegularFile(preferredFile)) {
                toEditFile.put(preferredSourceFilePath, preferredFile);
            }
        }

        // 不存在精准定位, 枚举以下文件，LinkedHashMap按插入顺序保证优先遍历
        List<String> rootFiles = List.of("src/App.vue", "src/router/index.js", "index.html", "vite.config.js", "vite.config.ts");
        for (String rootFile : rootFiles) {
            Path path = projectRoot.resolve(rootFile).normalize();
            if (Files.exists(path) && Files.isRegularFile(path)) {
                toEditFile.putIfAbsent(rootFile, path);
            }
        }


        Path srcDir = projectRoot.resolve("src");
        if (!Files.exists(srcDir)) {
            return toEditFile;
        }


        try (Stream<Path> pathStream = Files.walk(srcDir)) {
            pathStream.filter(Files::isRegularFile)  // 正式文件
                    .sorted(Comparator.comparing(Path::toString))
                    .forEach(path -> {
                        String relativePath = projectRoot.relativize(path).toString().replace("\\", "/");
                        if (isVueEditableSource(relativePath)) {
                            toEditFile.putIfAbsent(relativePath, path);
                        }
                    });
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "加载 Vue 项目文件失败");
        }
        return toEditFile;
    }

    private boolean isVueEditableSource(String relativePath) {
        return relativePath.endsWith(".vue") || relativePath.endsWith(".js") || relativePath.endsWith(".css");
    }




    //
    private LinkedHashMap<String, String> parseEditedFiles(String aiResponse) {
        LinkedHashMap<String, String> result = new LinkedHashMap<>();
        String normalized = StrUtil.nullToDefault(aiResponse, "").replace("\r\n", "\n").trim();
        int cursor = 0;
        while (cursor < normalized.length()) {
            int pathStart = normalized.indexOf(FILE_PATH_MARKER, cursor);
            if (pathStart < 0) {
                break;
            }
            int pathLineEnd = normalized.indexOf('\n', pathStart);
            if (pathLineEnd < 0) {
                break;
            }
            String relativePath = normalizeRelativePath(normalized.substring(pathStart + FILE_PATH_MARKER.length(), pathLineEnd).trim());
            int contentMarkerIndex = normalized.indexOf(FILE_CONTENT_MARKER, pathLineEnd);
            if (contentMarkerIndex < 0) {
                break;
            }
            int contentStart = contentMarkerIndex + FILE_CONTENT_MARKER.length();
            if (contentStart < normalized.length() && normalized.charAt(contentStart) == '\n') {
                contentStart++;
            }
            int nextPathStart = normalized.indexOf("\n" + FILE_PATH_MARKER, contentStart);
            String content;
            if (nextPathStart < 0) {
                content = normalized.substring(contentStart).trim();
                cursor = normalized.length();
            } else {
                content = normalized.substring(contentStart, nextPathStart).trim();
                cursor = nextPathStart + 1;
            }
            content = StrUtil.removeSuffix(content, "\n<<<END_FILE>>>");
            content = StrUtil.removeSuffix(content, "<<<END_FILE>>>");
            if (StrUtil.isNotBlank(relativePath)) {
                result.put(relativePath, content);
            }
        }
        return result;
    }

    private String readFile(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "读取文件失败: " + path);
        }
    }

    private void writeFile(Path path, String content) {
        try {
            FileUtil.mkParentDirs(path.toFile());
            Files.writeString(path, StrUtil.nullToDefault(content, ""), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "写入文件失败: " + path);
        }
    }

    private String normalizeRelativePath(String relativePath) {
        return StrUtil.blankToDefault(relativePath, "").replace("\\", "/").replaceFirst("^\\./", "").trim();
    }

    private record RefreshResult(boolean success, String message) {
    }

    private static final class SessionState {
        /** 应用 ID，作为会话的唯一标识 */
        private final Long appId;
        /** 项目根目录的绝对路径 */
        private final Path projectRoot;
        /** 代码生成类型：HTML / MULTI_FILE / VUE_PROJECT */
        private final CodeGenTypeEnum codeGenType;
        /** 前端传来的可视化编辑上下文（选中元素的信息） */
        private final VisualEditContext context;
        /** 白名单：相对路径 → 绝对路径，AI 只能修改这些文件 */
        private final LinkedHashMap<String, Path> writableFiles;
        /** 原始文件快照：相对路径 → 原始内容，用于回滚 */
        private final LinkedHashMap<String, String> originalSnapshots = new LinkedHashMap<>();
        /** 本次会话中被 AI 修改过的文件集合 */
        private final LinkedHashSet<String> editedFilePaths = new LinkedHashSet<>();
        /** 上次预览刷新时的构建错误信息 */
        private String lastPreviewError = "";
        /** 上次预览刷新是否成功（null 表示未刷新过） */
        private Boolean lastRefreshSuccess;
        /** 文件写入尝试次数，上限 2 次 */
        private int applyAttempts = 0;
        /** 预览刷新尝试次数，上限 2 次 */
        private int refreshAttempts = 0;
        /** 是否已执行回滚 */
        private boolean rolledBack = false;

        private SessionState(Long appId, Path projectRoot, CodeGenTypeEnum codeGenType, VisualEditContext context, LinkedHashMap<String, Path> writableFiles) {
            this.appId = appId;
            this.projectRoot = projectRoot;
            this.codeGenType = codeGenType;
            this.context = context;
            this.writableFiles = writableFiles;
        }
    }
}
