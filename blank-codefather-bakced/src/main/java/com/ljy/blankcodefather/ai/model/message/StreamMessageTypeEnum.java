package com.ljy.blankcodefather.ai.model.message;

import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import lombok.Getter;
import org.apache.commons.lang3.ObjectUtils;

@Getter
public enum StreamMessageTypeEnum {
    AI_RESPONSE("ai_response", "AI响应"),
    THINKING("thinking", "深度思考"),
    TOOL_REQUEST("tool_request", "工具请求"),
    TOOL_EXECUTED("tool_executed", "工具执行结果");



    private final String text;
    private final String value;

    StreamMessageTypeEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }

    public static StreamMessageTypeEnum getEnumByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (StreamMessageTypeEnum valueEnum : StreamMessageTypeEnum.values()) {
            if (valueEnum.getValue().equals(value)) {
                return valueEnum;
            }
        }
        return null;
    }

}
