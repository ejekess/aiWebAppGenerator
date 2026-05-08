package com.ljy.blankcodefather.ai.conversation;

import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlockTypeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationRoleEnum;
import com.ljy.blankcodefather.model.dto.conversation.ReplayPart;
import com.ljy.blankcodefather.model.dto.conversation.ReplayTurn;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ReplayAdapter {

    public List<ChatMessage> toChatMessages(ReplayTurn replayTurn) {
        List<ChatMessage> messages = new ArrayList<>();
        if (replayTurn == null || replayTurn.getParts() == null || replayTurn.getParts().isEmpty()) {
            return messages;
        }

        StringBuilder textBuilder = new StringBuilder();
        StringBuilder thinkingBuilder = new StringBuilder();
        for (ReplayPart part : replayTurn.getParts()) {
            if (part == null || StrUtil.isBlank(part.getType())) {
                continue;
            }
            if (ConversationBlockTypeEnum.THINKING.getValue().equals(part.getType())) {
                thinkingBuilder.append(StrUtil.blankToDefault(part.getText(), ""));
                continue;
            }
            if (ConversationBlockTypeEnum.TEXT.getValue().equals(part.getType())) {
                textBuilder.append(StrUtil.blankToDefault(part.getText(), ""));
                continue;
            }
            if (ConversationBlockTypeEnum.TOOL_CALL.getValue().equals(part.getType())) {
                textBuilder.append("\n[工具调用] ")
                        .append(StrUtil.blankToDefault(part.getName(), "tool"))
                        .append('\n');
                if (StrUtil.isNotBlank(part.getArgsText())) {
                    textBuilder.append(part.getArgsText()).append('\n');
                }
                continue;
            }
            if (ConversationBlockTypeEnum.TOOL_RESULT.getValue().equals(part.getType())) {
                textBuilder.append("\n[工具结果]\n")
                        .append(StrUtil.blankToDefault(part.getText(), ""))
                        .append('\n');
            }
        }

        String mergedText = textBuilder.toString().trim();
        String mergedThinking = thinkingBuilder.toString().trim();
        if (ConversationRoleEnum.USER.getValue().equals(replayTurn.getRole())) {
            if (StrUtil.isNotBlank(mergedText)) {
                messages.add(UserMessage.from(mergedText));
            }
            return messages;
        }
        if (StrUtil.isBlank(mergedText) && StrUtil.isBlank(mergedThinking)) {
            return messages;
        }
        messages.add(buildAssistantMessage(mergedText, mergedThinking));
        return messages;
    }

    private ChatMessage buildAssistantMessage(String text, String thinking) {
        AiMessage.Builder builder = AiMessage.builder()
                .text(StrUtil.nullToDefault(text, ""));
        if (StrUtil.isNotBlank(thinking)) {
            builder.thinking(thinking);
        }
        return builder.build();
    }
}
