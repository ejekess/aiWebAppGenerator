package com.ljy.blankcodefather.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.constant.UserConstant;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.exception.ThrowUtils;
import com.ljy.blankcodefather.mapper.AppMapper;
import com.ljy.blankcodefather.model.dto.chatHistory.ChatHistoryQueryRequest;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.model.entity.ChatHistory;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.model.enums.MessageTypeEnum;
import com.ljy.blankcodefather.service.UserService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.ljy.blankcodefather.mapper.ChatHistoryMapper;
import com.ljy.blankcodefather.service.ChatHistoryService;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class ChatHistoryServiceImpl extends ServiceImpl<ChatHistoryMapper, ChatHistory> implements ChatHistoryService {

    @Resource
    private UserService userService;

    @Resource
    private AppMapper appMapper;


    @Override
    public int loadHistoryMessageToChatMemory(Long appId, MessageWindowChatMemory chatMemoryStore, int maxCount)
    {
        try {
            /**
             * 根据appId查询最新的maxCount条聊天记录
             * limit从1开始,排除最新的用户消息
             */
            QueryWrapper queryWrapper = QueryWrapper.create()
                    .eq("appId", appId)
                    .orderBy(ChatHistory::getCreateTime, false) // 聊天记录按时间降序,新的在最前
                    .limit(1, maxCount);

            List<ChatHistory> chatHistoriyList = this.list(queryWrapper);

            if(CollUtil.isEmpty(chatHistoriyList))
            {
                return  0;
            }

            //翻转,老的在最前
            chatHistoriyList = chatHistoriyList.reversed();
            int loadCount = 0;

            chatMemoryStore.clear();
            for (ChatHistory chatHistory : chatHistoriyList) {
                if(MessageTypeEnum.USER.getValue().equals(chatHistory.getMassageType()))
                {
                    chatMemoryStore.add(UserMessage.from(chatHistory.getMessage()));
                    loadCount++;
                }
                else {
                    chatMemoryStore.add(AiMessage.from(chatHistory.getMessage()));
                    loadCount++;
                }
            }
            log.info("成功为 appId:{},加载了 {} 条历史对话", appId, loadCount);
            return loadCount;
        } catch (Exception e) {

            log.error("为 appId:{},加载历史对话失败, error: {}", appId, e.getMessage());
        }

        return 0;
    }

    @Override
    public long addChatHistory(Long appId, String messageType, String message, Long parentId, Long userId) {
        ChatHistory chatHistory = new ChatHistory();
        chatHistory.setAppId(appId);
        chatHistory.setMassageType(messageType);
        chatHistory.setMessage(message);
        chatHistory.setParentId(parentId);
        chatHistory.setUserId(userId);
        boolean result = this.save(chatHistory);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return chatHistory.getId();
    }

    @Override
    public boolean deleteChatHistoryByAppId(Long appId) {
        QueryWrapper queryWrapper = QueryWrapper.create().eq("appId", appId);
        return this.remove(queryWrapper);
    }





    @Override
    public QueryWrapper getQueryWrapper(ChatHistoryQueryRequest chatHistoryQueryRequest) {
        if (chatHistoryQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "请求参数为空");
        }
        Long id = chatHistoryQueryRequest.getId();
        Long appId = chatHistoryQueryRequest.getAppId();
        String message = chatHistoryQueryRequest.getMessage();
        String massageType = chatHistoryQueryRequest.getMassageType();
        Long userId = chatHistoryQueryRequest.getUserId();
        String sortedField = chatHistoryQueryRequest.getSortedField();
        String sortOrder = chatHistoryQueryRequest.getSortOrder();
        LocalDateTime localDateTime = chatHistoryQueryRequest.getLastCreateTime();
        QueryWrapper queryWrapper = QueryWrapper.create()
                .like("message", message)
                .eq("id", id)
                .eq("appId", appId)
                .eq("massageType", massageType)
                .eq("userId", userId);

        // 游标查询
        if(localDateTime != null)
        {
            queryWrapper.lt("createTime", localDateTime);
        }
        if(!StrUtil.isBlank(sortedField))
        {
            queryWrapper.orderBy(sortedField, "ascend".equals(sortOrder));
        }
        else {
            // 默认按创建时间降序
            queryWrapper.orderBy("createTime", false);
        }
        return queryWrapper;
    }




    /**
     * 游标查询方法，只适用于查询对话记录,所以chatHistoryQueryRequest其他字段是多余的，在代码中封装而不是一开始就传入
     * @param appId
     * @param lastCreateTime
     * @param loginUser
     * @return
     */
    @Override
    public Page<ChatHistory> listChatHistoryByPage(Long appId,int pageSize, LocalDateTime lastCreateTime , User loginUser) {

        if (appId == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "应用ID不能为空");
        }

        ThrowUtils.throwIf(pageSize<=0||pageSize>50, ErrorCode.PARAM_ERROR, "分页参数错误");
        ThrowUtils.throwIf(loginUser==null, ErrorCode.NOT_FOUND_ERROR);
        App app = appMapper.selectOneById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        if (!app.getUserId().equals(loginUser.getId()) && !UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        // 构建查询条件:
        ChatHistoryQueryRequest queryRequest = new ChatHistoryQueryRequest();
        queryRequest.setAppId(appId);
        queryRequest.setLastCreateTime(lastCreateTime);
        return  this.page(Page.of(1, pageSize), getQueryWrapper(queryRequest));
    }






}
