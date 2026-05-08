package com.ljy.blankcodefather.model.dto.conversation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReplayPart {

    private String type;

    private String text;

    private String id;

    private String name;

    private String argsText;

    private String toolCallId;

    public static ReplayPart text(String text) {
        return new ReplayPart(ConversationBlockTypeEnum.TEXT.getValue(), text, null, null, null, null);
    }

    public static ReplayPart thinking(String text) {
        return new ReplayPart(ConversationBlockTypeEnum.THINKING.getValue(), text, null, null, null, null);
    }

    public static ReplayPart toolCall(String id, String name, String argsText) {
        return new ReplayPart(ConversationBlockTypeEnum.TOOL_CALL.getValue(), null, id, name, argsText, null);
    }

    public static ReplayPart toolResult(String toolCallId, String text) {
        return new ReplayPart(ConversationBlockTypeEnum.TOOL_RESULT.getValue(), text, null, null, null, toolCallId);
    }
}
