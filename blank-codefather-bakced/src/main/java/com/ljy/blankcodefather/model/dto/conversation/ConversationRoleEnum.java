package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Getter;
import org.apache.commons.lang3.ObjectUtils;

@Getter
public enum ConversationRoleEnum {
    USER("user"),
    ASSISTANT("assistant");

    private final String value;

    ConversationRoleEnum(String value) {
        this.value = value;
    }

    public static ConversationRoleEnum getByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (ConversationRoleEnum roleEnum : values()) {
            if (roleEnum.value.equals(value)) {
                return roleEnum;
            }
        }
        return null;
    }
}
