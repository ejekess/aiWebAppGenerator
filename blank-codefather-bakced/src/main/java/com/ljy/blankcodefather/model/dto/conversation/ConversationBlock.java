package com.ljy.blankcodefather.model.dto.conversation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConversationBlock {

    private String type;

    private String text;

    private String id;

    private String name;

    private String argsText;

    private String toolCallId;

    private String kind;

    private String status;

    private String summary;

    private Map<String, Object> data;

    public static ConversationBlock text(String text) {
        ConversationBlock block = new ConversationBlock();
        block.setType(ConversationBlockTypeEnum.TEXT.getValue());
        block.setText(text);
        return block;
    }

    public static ConversationBlock thinking(String text) {
        ConversationBlock block = new ConversationBlock();
        block.setType(ConversationBlockTypeEnum.THINKING.getValue());
        block.setText(text);
        return block;
    }

    public static ConversationBlock toolCall(String id, String name, String argsText) {
        ConversationBlock block = new ConversationBlock();
        block.setType(ConversationBlockTypeEnum.TOOL_CALL.getValue());
        block.setId(id);
        block.setName(name);
        block.setArgsText(argsText);
        return block;
    }

    public static ConversationBlock toolResult(String toolCallId, String text) {
        ConversationBlock block = new ConversationBlock();
        block.setType(ConversationBlockTypeEnum.TOOL_RESULT.getValue());
        block.setToolCallId(toolCallId);
        block.setText(text);
        return block;
    }

    public static ConversationBlock context(String kind, Map<String, Object> data) {
        ConversationBlock block = new ConversationBlock();
        block.setType(ConversationBlockTypeEnum.CONTEXT.getValue());
        block.setKind(kind);
        block.setData(data == null ? Map.of() : new LinkedHashMap<>(data));
        return block;
    }

    public static ConversationBlock result(String kind, String status, String summary, Map<String, Object> data) {
        ConversationBlock block = new ConversationBlock();
        block.setType(ConversationBlockTypeEnum.RESULT.getValue());
        block.setKind(kind);
        block.setStatus(status);
        block.setSummary(summary);
        block.setData(data == null ? Map.of() : new LinkedHashMap<>(data));
        return block;
    }
}
