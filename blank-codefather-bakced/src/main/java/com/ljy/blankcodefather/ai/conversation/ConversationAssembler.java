package com.ljy.blankcodefather.ai.conversation;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlock;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlockTypeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationModeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationRoleEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationStreamFrame;
import com.ljy.blankcodefather.model.dto.conversation.ReplayPart;
import com.ljy.blankcodefather.model.dto.conversation.ReplayTurn;
import com.ljy.blankcodefather.service.ConversationTurnService;
import lombok.Data;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ConversationAssembler {

    @Resource
    private ConversationTurnService conversationTurnService;

    public AssistantTurnState beginAssistantTurn(Long appId, Long userId, ConversationModeEnum mode) {
        AssistantTurnState state = new AssistantTurnState();
        state.setTurnId(IdUtil.getSnowflakeNextId());
        state.setAppId(appId);
        state.setUserId(userId);
        state.setMode(mode);
        return state;
    }

    public int ensureStreamingBlock(AssistantTurnState state, ConversationBlockTypeEnum type) {
        Integer existingIndex = state.getStreamingBlockIndexes().get(type.getValue());
        if (existingIndex != null) {
            return existingIndex;
        }
        ConversationBlock block = switch (type) {
            case TEXT -> ConversationBlock.text("");
            case THINKING -> ConversationBlock.thinking("");
            default -> throw new IllegalArgumentException("不支持的流式 block 类型: " + type.getValue());
        };
        ReplayPart replayPart = switch (type) {
            case TEXT -> ReplayPart.text("");
            case THINKING -> ReplayPart.thinking("");
            default -> throw new IllegalArgumentException("不支持的流式 replay 类型: " + type.getValue());
        };
        int index = addBlock(state, block, replayPart);
        state.getStreamingBlockIndexes().put(type.getValue(), index);
        return index;
    }

    public int addBlock(AssistantTurnState state, ConversationBlock block, ReplayPart replayPart) {
        int index = state.getBlocks().size();
        state.getBlocks().add(block);
        if (replayPart != null) {
            state.getReplayTurn().getParts().add(replayPart);
            state.getBlockToReplayIndex().put(index, state.getReplayTurn().getParts().size() - 1);
        }
        return index;
    }

    public void appendDelta(AssistantTurnState state, int blockIndex, String delta) {
        if (StrUtil.isBlank(delta)) {
            return;
        }
        ConversationBlock block = state.getBlocks().get(blockIndex);
        block.setText(StrUtil.blankToDefault(block.getText(), "") + delta);
        Integer replayIndex = state.getBlockToReplayIndex().get(blockIndex);
        if (replayIndex != null) {
            ReplayPart replayPart = state.getReplayTurn().getParts().get(replayIndex);
            replayPart.setText(StrUtil.blankToDefault(replayPart.getText(), "") + delta);
        }
    }

    public void addFinalBlocks(AssistantTurnState state, List<ConversationBlock> blocks) {
        if (blocks == null) {
            return;
        }
        for (ConversationBlock block : blocks) {
            addBlock(state, block, null);
        }
    }

    public long persist(AssistantTurnState state) {
        return conversationTurnService.addTurn(
                state.getTurnId(),
                state.getAppId(),
                ConversationRoleEnum.ASSISTANT,
                state.getMode(),
                state.getBlocks(),
                state.getReplayTurn().getParts().isEmpty() ? null : state.getReplayTurn(),
                state.getUserId()
        );
    }

    public String encodeStart(AssistantTurnState state) {
        return encodeFrame(ConversationStreamFrame.start(String.valueOf(state.getTurnId()),
                ConversationRoleEnum.ASSISTANT.getValue(), state.getMode().getValue()));
    }

    public String encodeBlock(AssistantTurnState state, int index) {
        state.getEmittedBlockIndexes().add(index);
        return encodeFrame(ConversationStreamFrame.block(String.valueOf(state.getTurnId()), index, state.getBlocks().get(index)));
    }

    public String encodeDelta(AssistantTurnState state, int index, String delta) {
        return encodeFrame(ConversationStreamFrame.delta(String.valueOf(state.getTurnId()), index, delta));
    }

    public String encodeDone(AssistantTurnState state) {
        return encodeFrame(ConversationStreamFrame.done(String.valueOf(state.getTurnId())));
    }

    public String encodeError(AssistantTurnState state, String code, String message) {
        return encodeFrame(ConversationStreamFrame.error(String.valueOf(state.getTurnId()), code, message));
    }

    private String encodeFrame(ConversationStreamFrame frame) {
        return JSONUtil.toJsonStr(frame) + "\n";
    }

    @Data
    public static class AssistantTurnState {
        private Long turnId;
        private Long appId;
        private Long userId;
        private ConversationModeEnum mode;
        private ReplayTurn replayTurn = new ReplayTurn();
        private List<ConversationBlock> blocks = new ArrayList<>();
        private Map<Integer, Integer> blockToReplayIndex = new HashMap<>();
        private Map<String, Integer> streamingBlockIndexes = new HashMap<>();
        private Set<Integer> emittedBlockIndexes = new HashSet<>();

        public AssistantTurnState() {
            replayTurn.setRole(ConversationRoleEnum.ASSISTANT.getValue());
        }
    }
}
