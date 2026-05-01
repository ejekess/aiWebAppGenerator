package com.ljy.blankcodefather.service;

import com.ljy.blankcodefather.model.dto.chatHistory.ChatHistoryQueryRequest;
import com.ljy.blankcodefather.model.entity.User;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.ljy.blankcodefather.model.entity.ChatHistory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;

import java.time.LocalDateTime;

public interface ChatHistoryService extends IService<ChatHistory> {


    long addChatHistory(Long appId, String messageType, String message, Long parentId, Long userId);

    boolean deleteChatHistoryByAppId(Long appId);


    QueryWrapper getQueryWrapper(ChatHistoryQueryRequest chatHistoryQueryRequest);


    int  loadHistoryMessageToChatMemory(Long appId, MessageWindowChatMemory chatMemoryStore, int maxCount);

    Page<ChatHistory> listChatHistoryByPage(Long appId, int pageSize, LocalDateTime lastCreateTime , User loginUser);
}
