package com.ljy.blankcodefather.ai.model.message;

import cn.hutool.json.JSONUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 发给前端的统一流消息格式。
 * 保留 d 字段是为了兼容当前前端的增量拼接逻辑，
 * 同时新增 type 字段，方便后续前端把 thinking 折叠展示出来。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class ClientStreamMessage extends StreamMessage {

    public static final String PREFIX = "__CLIENT_STREAM__";

    /**
     * 兼容现有前端，增量内容仍然放在 d 字段中。
     */
    private String d;

    public ClientStreamMessage(String type, String d) {
        super(type);
        this.d = d;
    }

    /**
     * 将 type + 显示文本编码为带 SSE 前缀的 JSON 字符串。
     * 供 JsonMessageStreamHandler / VisualEditServiceImpl 统一复用。
     */
    public static String encode(String type, String displayText) {
        return PREFIX + JSONUtil.toJsonStr(new ClientStreamMessage(type, displayText));
    }
}
