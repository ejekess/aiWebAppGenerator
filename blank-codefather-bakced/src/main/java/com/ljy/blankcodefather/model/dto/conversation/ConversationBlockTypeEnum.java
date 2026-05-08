package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Getter;

@Getter
public enum ConversationBlockTypeEnum {
    TEXT("text"),
    THINKING("thinking"),
    TOOL_CALL("tool_call"),
    TOOL_RESULT("tool_result"),
    CONTEXT("context"),
    RESULT("result");

    private final String value;

    ConversationBlockTypeEnum(String value) {
        this.value = value;
    }
}
