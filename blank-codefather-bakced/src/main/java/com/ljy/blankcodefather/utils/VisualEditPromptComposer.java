package com.ljy.blankcodefather.utils;

import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditContext;
import org.springframework.stereotype.Component;

@Component
public class VisualEditPromptComposer {

    public String buildModelPrompt(CodeGenTypeEnum codeGenType, VisualEditContext context, String userMessage) {
        return """
                【编辑模式】页面片段级可视化编辑
                【应用类型】%s
                【用户诉求】%s
                【选中元素标签】%s
                【选中元素文本】%s
                【CSS选择器】%s
                【DOM路径】%s
                【元素HTML】%s
                【容器选择器】%s
                【容器文本摘要】%s
                【页面路径】%s
                【优先源码文件】%s

                请严格走工具链完成修改，不要凭空假设文件内容。
                """.formatted(
                codeGenType.getValue(),
                userMessage,
                StrUtil.blankToDefault(context.getElementTag(), "-"),
                StrUtil.blankToDefault(context.getElementText(), "-"),
                StrUtil.blankToDefault(context.getCssSelector(), "-"),
                StrUtil.blankToDefault(context.getDomPath(), "-"),
                StrUtil.blankToDefault(context.getOuterHtml(), "-"),
                StrUtil.blankToDefault(context.getContainerSelector(), "-"),
                StrUtil.blankToDefault(context.getContainerTextSummary(), "-"),
                StrUtil.blankToDefault(context.getPagePath(), "-"),
                StrUtil.blankToDefault(context.getSourceFilePath(), "-")
        ).trim();
    }
}
