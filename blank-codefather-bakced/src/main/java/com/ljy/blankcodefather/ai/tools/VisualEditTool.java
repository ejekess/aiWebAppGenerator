package com.ljy.blankcodefather.ai.tools;

import com.ljy.blankcodefather.service.impl.VisualEditWorkspaceService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * 可视化编辑专用工具。
 * 这些工具负责“灵活决策步骤”的执行入口，真正的安全边界仍在本地工作区服务内。
 */
@Component
public class VisualEditTool {

    @Resource
    private VisualEditWorkspaceService visualEditWorkspaceService;

    @Tool("读取当前选中页面片段的上下文、白名单和候选文件清单。进入可视化编辑时优先调用。")
    public String getSelectedElementContext(@ToolMemoryId Long appId) {
        return visualEditWorkspaceService.getSelectedElementContext(appId);
    }

    @Tool("读取可编辑文件内容。relativePaths 为空或传 * 时，html/multi_file 返回全部白名单文件，vue_project 返回优先文件子集。多个路径用逗号或换行分隔。")
    public String readEditableFiles(
            @P("要读取的相对路径列表，多个路径用逗号或换行分隔；传 * 表示读取默认候选文件")
            String relativePaths,
            @ToolMemoryId Long appId) {
        return visualEditWorkspaceService.readEditableFiles(appId, relativePaths);
    }

    @Tool("写入一个或多个完整文件。fileBlocks 必须严格使用 FILE_PATH / FILE_CONTENT / <<<END_FILE>>> 协议，并且只能写白名单文件。")
    public String applyEditedFiles(
            @P("""
                    一个或多个文件块，格式必须严格如下：
                    FILE_PATH: src/App.vue
                    FILE_CONTENT:
                    完整文件内容
                    <<<END_FILE>>>

                    多个文件时顺序连续拼接。
                    """)
            String fileBlocks,
            @ToolMemoryId Long appId) {
        return visualEditWorkspaceService.applyEditedFiles(appId, fileBlocks);
    }

    @Tool("刷新预览并验证结果。vue_project 会重新构建；html/multi_file 只做预览就绪校验。每次会话最多调用两次。")
    public String refreshPreview(@ToolMemoryId Long appId) {
        return visualEditWorkspaceService.refreshPreview(appId);
    }

    @Tool("读取最近一次 refreshPreview 的错误输出。只有 refreshPreview 失败后才有意义。")
    public String getPreviewErrors(@ToolMemoryId Long appId) {
        return visualEditWorkspaceService.getPreviewErrors(appId);
    }

    @Tool("回滚本次会话已写入的文件，并尽量恢复预览。第二次刷新仍失败时必须调用。")
    public String rollbackLastUpdate(@ToolMemoryId Long appId) {
        return visualEditWorkspaceService.rollbackLastUpdate(appId);
    }
}
