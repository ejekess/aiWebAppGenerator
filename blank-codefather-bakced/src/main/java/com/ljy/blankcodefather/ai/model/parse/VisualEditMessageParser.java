package com.ljy.blankcodefather.ai.model.parse;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditContext;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditMessageParseResult;
import com.ljy.blankcodefather.model.enums.MessageTypeEnum;
import org.springframework.stereotype.Component;

/**
 * 解析 message 头部的可视化编辑协议块。
 * 对外接口继续只保留 appId + message，避免为了编辑模式再扩一套路由参数。
 */
@Component
public class VisualEditMessageParser {

    public static final String PROTOCOL_START = "[BC_VISUAL_EDIT]";
    public static final String PROTOCOL_END = "[/BC_VISUAL_EDIT]";

    public VisualEditMessageParseResult parse(String rawMessage) {
        if (StrUtil.isBlank(rawMessage)) {
            return VisualEditMessageParseResult.normal(rawMessage);
        }

        boolean containsProtocolStart = rawMessage.contains(PROTOCOL_START);
        boolean containsProtocolEnd = rawMessage.contains(PROTOCOL_END);
        if (!containsProtocolStart && !containsProtocolEnd) {
            return VisualEditMessageParseResult.normal(rawMessage.trim());
        }

        int startIndex = rawMessage.indexOf(PROTOCOL_START);
        if (startIndex == -1 || startIndex > 0) {
            return VisualEditMessageParseResult.invalid("可视化编辑协议不完整");
        }
        int endIndex = rawMessage.indexOf(PROTOCOL_END);
        if (endIndex == -1 || endIndex <= startIndex) {
            return VisualEditMessageParseResult.invalid("可视化编辑协议不完整");
        }

        String jsonBlock = rawMessage.substring(startIndex + PROTOCOL_START.length(), endIndex).trim();
        String cleanUserMessage = rawMessage.substring(endIndex + PROTOCOL_END.length()).trim();
        if (StrUtil.isBlank(jsonBlock)) {
            return VisualEditMessageParseResult.invalid("可视化编辑上下文不能为空");
        }
        if (StrUtil.isBlank(cleanUserMessage)) {
            return VisualEditMessageParseResult.invalid("编辑诉求不能为空");
        }

        try {
            VisualEditContext context = JSONUtil.toBean(jsonBlock, VisualEditContext.class);
            validateContext(context);
            return VisualEditMessageParseResult.visualEdit(cleanUserMessage, context);
        } catch (Exception e) {
            return VisualEditMessageParseResult.invalid("可视化编辑协议 JSON 解析失败");
        }
    }

    private void validateContext(VisualEditContext context) {
        if (context == null) {
            throw new IllegalArgumentException("可视化编辑上下文为空");
        }

        // 至少要有一个核心定位字段，避免模型只拿到一句自然语言就去盲改页面。
        boolean hasLocator = StrUtil.isNotBlank(context.getCssSelector())
                || StrUtil.isNotBlank(context.getDomPath())
                || StrUtil.isNotBlank(context.getOuterHtml());
        if (!hasLocator) {
            throw new IllegalArgumentException("缺少可视化编辑定位信息");
        }
    }
}
