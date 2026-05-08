package com.ljy.blankcodefather.service;

import com.ljy.blankcodefather.model.dto.conversation.ConversationBlock;
import com.ljy.blankcodefather.model.dto.conversation.ConversationModeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationRoleEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationTurnQueryRequest;
import com.ljy.blankcodefather.model.dto.conversation.ConversationTurnVO;
import com.ljy.blankcodefather.model.dto.conversation.ReplayTurn;
import com.ljy.blankcodefather.model.entity.ConversationTurn;
import com.ljy.blankcodefather.model.entity.User;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;

import java.time.LocalDateTime;
import java.util.List;

public interface ConversationTurnService extends IService<ConversationTurn> {

    long addTurn(Long id, Long appId, ConversationRoleEnum role, ConversationModeEnum mode,
                 List<ConversationBlock> blocks, ReplayTurn replayTurn, Long userId);

    boolean deleteByAppId(Long appId);

    QueryWrapper getQueryWrapper(ConversationTurnQueryRequest queryRequest);

    int loadReplayToChatMemory(Long appId, MessageWindowChatMemory chatMemoryStore, int maxCount);

    int loadReplayToChatMemory(Long appId, MessageWindowChatMemory chatMemoryStore, int maxCount,
                               boolean skipAssistantWithoutThinking);

    Page<ConversationTurnVO> listConversationTurnByPage(Long appId, int pageSize, LocalDateTime lastCreateTime, User loginUser);

    Page<ConversationTurnVO> pageConversationTurnVO(ConversationTurnQueryRequest queryRequest);
}
