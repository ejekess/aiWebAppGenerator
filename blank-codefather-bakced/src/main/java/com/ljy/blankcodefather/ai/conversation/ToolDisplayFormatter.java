package com.ljy.blankcodefather.ai.conversation;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ToolDisplayFormatter {

    public String renderToolResult(String toolName, String arguments, String result) {
        if ("applyEditedFiles".equals(toolName)) {
            List<FileBlock> blocks = parseVisualEditFileBlocks(arguments);
            if (!blocks.isEmpty()) {
                return renderFileBlocks(blocks);
            }
        }

        JSONObject jsonObject = parseArguments(arguments);
        if (jsonObject != null) {
            ToolFilePreview filePreview = parseLegacyToolFilePreview(jsonObject);
            if (filePreview != null) {
                return renderFileBlocks(List.of(new FileBlock(filePreview.relativeFilePath(), filePreview.content())));
            }
        }

        return "\n[工具调用] " + toolName + "\n```\n" + StrUtil.blankToDefault(result, "(empty)") + "\n```\n";
    }

    private String renderFileBlocks(List<FileBlock> blocks) {
        StringBuilder sb = new StringBuilder();
        for (FileBlock block : blocks) {
            String suffix = FileUtil.getSuffix(block.filePath());
            sb.append("[工具调用] 写入文件 ").append(block.filePath()).append("\n");
            sb.append("```").append(suffix).append("\n");
            sb.append(block.content()).append("\n");
            sb.append("```\n\n");
        }
        return "\n" + sb + "\n";
    }

    private JSONObject parseArguments(String arguments) {
        if (!JSONUtil.isTypeJSON(arguments)) {
            return null;
        }
        try {
            return JSONUtil.parseObj(arguments);
        } catch (Exception ignored) {
            return null;
        }
    }

    private ToolFilePreview parseLegacyToolFilePreview(JSONObject jsonObject) {
        String relativeFilePath = jsonObject.getStr("relativeFilePath");
        if (StrUtil.isNotBlank(relativeFilePath)) {
            return new ToolFilePreview(relativeFilePath, stringifyContent(relativeFilePath, jsonObject.get("content")));
        }
        String fileBlock = jsonObject.getStr("fileBlock");
        if (StrUtil.isBlank(fileBlock)) {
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
            String filePath = normalizedBlock.substring(pathMarker.length(), pathEnd).trim();
            for (String contentMarker : contentMarkers) {
                int contentStart = normalizedBlock.indexOf(contentMarker);
                if (contentStart >= 0) {
                    String content = normalizedBlock.substring(contentStart + contentMarker.length());
                    return new ToolFilePreview(filePath, stringifyContent(filePath, content));
                }
            }
        }
        return null;
    }

    private List<FileBlock> parseVisualEditFileBlocks(String arguments) {
        List<FileBlock> blocks = new ArrayList<>();
        if (StrUtil.isBlank(arguments)) {
            return blocks;
        }
        String normalized = arguments.replace("\r\n", "\n").trim();
        int pos = 0;
        while (pos < normalized.length()) {
            int pathIdx = normalized.indexOf("FILE_PATH:", pos);
            if (pathIdx < 0) {
                break;
            }
            int pathEnd = normalized.indexOf('\n', pathIdx);
            if (pathEnd < 0) {
                break;
            }
            String filePath = normalized.substring(pathIdx + "FILE_PATH:".length(), pathEnd).trim();
            int contentIdx = normalized.indexOf("FILE_CONTENT:", pathEnd);
            if (contentIdx < 0) {
                break;
            }
            int contentStart = normalized.indexOf('\n', contentIdx);
            if (contentStart < 0) {
                break;
            }
            contentStart++;
            int endIdx = normalized.indexOf("<<<END_FILE>>>", contentStart);
            String content;
            if (endIdx >= 0) {
                content = normalized.substring(contentStart, endIdx).trim();
                pos = endIdx + "<<<END_FILE>>>".length();
            } else {
                content = normalized.substring(contentStart).trim();
                pos = normalized.length();
            }
            blocks.add(new FileBlock(filePath, content));
        }
        return blocks;
    }

    private String stringifyContent(String relativeFilePath, Object content) {
        if (content == null) {
            return "";
        }
        if (content instanceof CharSequence text) {
            String rawText = text.toString();
            if (relativeFilePath.toLowerCase().endsWith(".json") && JSONUtil.isTypeJSON(rawText)) {
                return JSONUtil.toJsonPrettyStr(JSONUtil.parse(rawText));
            }
            return rawText;
        }
        if (relativeFilePath.toLowerCase().endsWith(".json")) {
            return JSONUtil.toJsonPrettyStr(content);
        }
        return JSONUtil.toJsonStr(content);
    }

    private record ToolFilePreview(String relativeFilePath, String content) {
    }

    private record FileBlock(String filePath, String content) {
    }
}
