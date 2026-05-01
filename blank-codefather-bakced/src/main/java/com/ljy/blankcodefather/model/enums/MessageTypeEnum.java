package com.ljy.blankcodefather.model.enums;

import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
public enum MessageTypeEnum {

    USER("用户消息", "user"),

    AI("AI消息", "ai");

    private final String text;

    private final String value;

    private static final Map<String, MessageTypeEnum> VALUE_MAP = new HashMap<>();

    static {
        for (MessageTypeEnum type : values()) {
            VALUE_MAP.put(type.value, type);
        }
    }

    MessageTypeEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }

    public static MessageTypeEnum getEnumByValue(String value) {
        return VALUE_MAP.get(value);
    }

    public static boolean isValid(String value) {
        return VALUE_MAP.containsKey(value);
    }
}
