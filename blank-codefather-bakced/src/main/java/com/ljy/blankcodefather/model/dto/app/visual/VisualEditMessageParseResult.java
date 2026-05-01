package com.ljy.blankcodefather.model.dto.app.visual;

/**
 * 解析用户消息后的结果。
 * - visualEdit=true 表示进入页面片段编辑链路
 * - invalid=true 表示协议块存在但格式非法，应该直接报参数错误
 */
public record VisualEditMessageParseResult(
        boolean visualEdit,
        boolean invalid,
        String cleanUserMessage,
        String errorMessage,
        VisualEditContext context
) {

    public static VisualEditMessageParseResult normal(String cleanUserMessage) {
        return new VisualEditMessageParseResult(false, false, cleanUserMessage, null, null);
    }

    public static VisualEditMessageParseResult invalid(String errorMessage) {
        return new VisualEditMessageParseResult(false, true, null, errorMessage, null);
    }

    public static VisualEditMessageParseResult visualEdit(String cleanUserMessage, VisualEditContext context) {
        return new VisualEditMessageParseResult(true, false, cleanUserMessage, null, context);
    }
}
