package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Getter;
import org.apache.commons.lang3.ObjectUtils;

@Getter
public enum ConversationModeEnum {
    CHAT("chat"),
    VISUAL_EDIT("visual_edit");

    private final String value;

    ConversationModeEnum(String value) {
        this.value = value;
    }

    public static ConversationModeEnum getByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (ConversationModeEnum modeEnum : values()) {
            if (modeEnum.value.equals(value)) {
                return modeEnum;
            }
        }
        return null;
    }
}
