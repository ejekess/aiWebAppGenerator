package com.ljy.blankcodefather.ai.tools;

import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.constant.AppConstant;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;


import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;


@Slf4j
@Component
public class FileWriteTool {

    @Tool
    public String writeFile(
            @P("""
                    单个文件描述字符串，必须严格使用下面的格式：
                    FILE_PATH: src/main.js
                    FILE_CONTENT:
                    文件原文内容
                    不要传 JSON 对象，不要省略 FILE_PATH 和 FILE_CONTENT 标记
                    """)
            String fileBlock,
            @ToolMemoryId Long appId) {
        String relativeFilePath = "unknown-file";
        try {
            ParsedFile parsedFile = parseFileBlock(fileBlock);
            if (parsedFile == null) {
                return "文件写入失败: fileBlock 格式错误";
            }

            relativeFilePath = parsedFile.relativeFilePath();
            Path inputPath = Paths.get(relativeFilePath);
            if (inputPath.isAbsolute()) {
                return "文件写入失败: 不允许使用绝对路径";
            }
            String projectDirName = "vue_project_"+appId;
            Path projectDir = Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, projectDirName)
                    .toAbsolutePath()
                    .normalize();
            Path path = projectDir.resolve(relativeFilePath)
                    .normalize();
            if (!path.startsWith(projectDir)) {
                return "文件写入失败: 路径越界";
            }

            // 创建父目录
            Path parentDir = path.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
            }

            String normalizedContent = normalizeContent(relativeFilePath, parsedFile.content());

            // 写入文件
            Files.write(path, normalizedContent.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);
            log.info("文件写入成功: {}", path.toAbsolutePath());
            return "SUCCESS: " + relativeFilePath;
        }
        catch (Exception e) {
            String errorMessage = "文件写入失败: " + relativeFilePath;
            log.error(errorMessage, e);
            return errorMessage;
        }
    }

    /**
     * 使用单参数协议替代多个业务参数，能明显降低模型拼错工具参数 JSON 的概率。
     * 这里同时兼容 PATH / CONTENT 的简写，尽量减少提示词微调后的切换成本。
     */
    private ParsedFile parseFileBlock(String fileBlock) {
        if (fileBlock == null || fileBlock.isBlank()) {
            return null;
        }

        String normalizedBlock = fileBlock.replace("\r\n", "\n").trim();
        String[] pathMarkers = {"FILE_PATH:", "PATH:"};
        String[] contentMarkers = {"\nFILE_CONTENT:\n", "\nCONTENT:\n"};

        for (String pathMarker : pathMarkers) {
            if (!normalizedBlock.startsWith(pathMarker)) {
                continue;
            }
            int pathEnd = normalizedBlock.indexOf('\n');
            if (pathEnd < 0) {
                return null;
            }

            String relativeFilePath = normalizedBlock.substring(pathMarker.length(), pathEnd).trim();
            if (relativeFilePath.isEmpty()) {
                return null;
            }

            String content = extractContent(normalizedBlock, contentMarkers);
            if (content == null) {
                return null;
            }
            return new ParsedFile(relativeFilePath, content);
        }
        return null;
    }

    private String extractContent(String normalizedBlock, String[] contentMarkers) {
        for (String contentMarker : contentMarkers) {
            int contentStart = normalizedBlock.indexOf(contentMarker);
            if (contentStart >= 0) {
                return normalizedBlock.substring(contentStart + contentMarker.length());
            }
        }
        return null;
    }

    /**
     * 最小兜底：
     * 1. 普通文本文件按原样写入
     * 2. JSON 文件如果本身已经是合法 JSON 字符串，则做一次标准化格式输出
     */
    private String normalizeContent(String relativeFilePath, String content) {
        if (content == null) {
            return "";
        }

        if (isJsonFile(relativeFilePath) && JSONUtil.isTypeJSON(content)) {
            return JSONUtil.toJsonPrettyStr(JSONUtil.parse(content));
        }
        return content;
    }

    private boolean isJsonFile(String relativeFilePath) {
        return relativeFilePath != null && relativeFilePath.toLowerCase().endsWith(".json");
    }

    /**
     * 嵌套 record 默认就是 static，这里不显式声明，避免你前面遇到的语法问题。
     */
    private record ParsedFile(String relativeFilePath, String content) {
    }
}
