package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ConversationStreamFrame {

    private String type;

    private String turnId;

    private String role;

    private String mode;

    private Integer index;

    private ConversationBlock block;

    private String text;

    private String code;

    private String message;

    public static ConversationStreamFrame start(String turnId, String role, String mode) {
        ConversationStreamFrame frame = new ConversationStreamFrame();
        frame.setType("start");
        frame.setTurnId(turnId);
        frame.setRole(role);
        frame.setMode(mode);
        return frame;
    }

    public static ConversationStreamFrame block(String turnId, int index, ConversationBlock block) {
        ConversationStreamFrame frame = new ConversationStreamFrame();
        frame.setType("block");
        frame.setTurnId(turnId);
        frame.setIndex(index);
        frame.setBlock(block);
        return frame;
    }

    public static ConversationStreamFrame delta(String turnId, int index, String text) {
        ConversationStreamFrame frame = new ConversationStreamFrame();
        frame.setType("delta");
        frame.setTurnId(turnId);
        frame.setIndex(index);
        frame.setText(text);
        return frame;
    }

    public static ConversationStreamFrame done(String turnId) {
        ConversationStreamFrame frame = new ConversationStreamFrame();
        frame.setType("done");
        frame.setTurnId(turnId);
        return frame;
    }

    public static ConversationStreamFrame error(String turnId, String code, String message) {
        ConversationStreamFrame frame = new ConversationStreamFrame();
        frame.setType("error");
        frame.setTurnId(turnId);
        frame.setCode(code);
        frame.setMessage(message);
        return frame;
    }
}
