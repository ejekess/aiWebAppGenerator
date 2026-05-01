package com.ljy.blankcodefather.model.dto.app.visual;

import lombok.Data;

/**
 * 可视化编辑协议里携带的页面片段上下文。
 * 这里描述的是“预览中被选中的页面区域”，而不是某个固定框架组件。
 */
@Data
public class VisualEditContext {

    /**
     * 选中元素标签名，例如 h1 / button / section。
     */
    private String elementTag;

    /**
     * 选中元素的文本摘要，便于模型快速理解当前区域。
     */
    private String elementText;

    /**
     * 选中元素的 CSS 选择器。
     */
    private String cssSelector;

    /**
     * 选中元素在 DOM 树中的路径。
     */
    private String domPath;

    /**
     * 选中元素的外层 HTML，长度由前端做过裁剪，避免 GET URL 过长。
     */
    private String outerHtml;

    /**
     * 选中元素所属的最近可编辑区块选择器。
     */
    private String containerSelector;

    /**
     * 所属区块的文本摘要。
     */
    private String containerTextSummary;

    /**
     * 当前预览页面路径。
     */
    private String pagePath;

    /**
     * 前端认知到的代码生成类型，后端会与应用真实类型做一次校验。
     */
    private String codeGenType;

    /**
     * 如果预览侧能够映射到源码文件，就优先回传该字段。
     * Vue 项目里它是一个重要但非强依赖的定位增强项。
     */
    private String sourceFilePath;
}
