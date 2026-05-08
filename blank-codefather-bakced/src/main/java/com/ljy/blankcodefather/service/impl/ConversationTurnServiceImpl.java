package com.ljy.blankcodefather.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljy.blankcodefather.ai.conversation.ReplayAdapter;
import com.ljy.blankcodefather.constant.UserConstant;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.exception.ThrowUtils;
import com.ljy.blankcodefather.mapper.AppMapper;
import com.ljy.blankcodefather.mapper.ConversationTurnMapper;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlock;
import com.ljy.blankcodefather.model.dto.conversation.ConversationBlockTypeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationModeEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationRoleEnum;
import com.ljy.blankcodefather.model.dto.conversation.ConversationTurnQueryRequest;
import com.ljy.blankcodefather.model.dto.conversation.ConversationTurnVO;
import com.ljy.blankcodefather.model.dto.conversation.ReplayTurn;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.model.entity.ConversationTurn;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.service.ConversationTurnService;
import com.ljy.blankcodefather.service.UserService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class ConversationTurnServiceImpl extends ServiceImpl<ConversationTurnMapper, ConversationTurn> implements ConversationTurnService {

    @Resource
    private UserService userService;

    @Resource
    private AppMapper appMapper;

    @Resource
    private ObjectMapper objectMapper;

    @Resource
    private ReplayAdapter replayAdapter;

    @Override
    public long addTurn(Long id, Long appId, ConversationRoleEnum role, ConversationModeEnum mode,
                        List<ConversationBlock> blocks, ReplayTurn replayTurn, Long userId) {
        ThrowUtils.throwIf(appId == null || role == null || mode == null, ErrorCode.PARAM_ERROR, "会话回合参数错误");
        Long turnId = id == null ? IdUtil.getSnowflakeNextId() : id;
        LocalDateTime now = LocalDateTime.now();
        ConversationTurn turn = ConversationTurn.builder()
                .id(turnId)
                .appId(appId)
                .role(role.getValue())
                .mode(mode.getValue())
                .contentJson(writeValueAsString(blocks == null ? List.of() : blocks))
                .plainText(projectPlainText(blocks))
                .replayJson(replayTurn == null ? null : writeValueAsString(replayTurn))
                .userId(userId)
                .createdAt(now)
                .updatedAt(now)
                .isDeleted(0)
                .build();
        boolean result = this.save(turn);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return turnId;
    }

    @Override
    public boolean deleteByAppId(Long appId) {
        QueryWrapper queryWrapper = QueryWrapper.create().eq("app_id", appId);
        return this.remove(queryWrapper);
    }

    @Override
    public QueryWrapper getQueryWrapper(ConversationTurnQueryRequest queryRequest) {
        if (queryRequest == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "请求参数为空");
        }
        QueryWrapper queryWrapper = QueryWrapper.create()
                .eq("id", queryRequest.getId())
                .eq("app_id", queryRequest.getAppId())
                .eq("role", queryRequest.getMessageType())
                .eq("user_id", queryRequest.getUserId())
                .like("plain_text", queryRequest.getPlainText());
        if (queryRequest.getLastCreateTime() != null) {
            queryWrapper.lt("created_at", queryRequest.getLastCreateTime());
        }
        if (StrUtil.isNotBlank(queryRequest.getSortedField())) {
            queryWrapper.orderBy(queryRequest.getSortedField(), "ascend".equals(queryRequest.getSortOrder()));
        } else {
            queryWrapper.orderBy("created_at", false);
        }
        return queryWrapper;
    }

    @Override
    public int loadReplayToChatMemory(Long appId, MessageWindowChatMemory chatMemoryStore, int maxCount) {
        return loadReplayToChatMemory(appId, chatMemoryStore, maxCount, false);
    }

    @Override
    public int loadReplayToChatMemory(Long appId, MessageWindowChatMemory chatMemoryStore, int maxCount,
                                      boolean skipAssistantWithoutThinking) {
        try {
            QueryWrapper queryWrapper = QueryWrapper.create()
                    .eq("app_id", appId)
                    .orderBy(ConversationTurn::getCreatedAt, false)
                    .limit(1, maxCount);

            List<ConversationTurn> turnList = this.list(queryWrapper);
            if (CollUtil.isEmpty(turnList)) {
                return 0;
            }

            turnList = turnList.reversed();
            int loadCount = 0;
            chatMemoryStore.clear();
            for (ConversationTurn turn : turnList) {
                ReplayTurn replayTurn = parseReplayTurn(turn.getReplayJson());
                if (replayTurn == null) {
                    continue;
                }
                if (skipAssistantWithoutThinking && isAssistantWithoutThinking(replayTurn)) {
                    log.info("跳过缺少 thinking 的 assistant replay, appId:{}, turnId:{}", appId, turn.getId());
                    continue;
                }
                List<ChatMessage> messages = replayAdapter.toChatMessages(replayTurn);
                for (ChatMessage message : messages) {
                    chatMemoryStore.add(message);
                    loadCount++;
                }
            }
            log.info("成功为 appId:{}, 加载 {} 条 replay 消息", appId, loadCount);
            return loadCount;
        } catch (Exception e) {
            log.error("为 appId:{}, 加载 replay 失败, error: {}", appId, e.getMessage(), e);
            return 0;
        }
    }

    private boolean isAssistantWithoutThinking(ReplayTurn replayTurn) {
        if (replayTurn == null || !ConversationRoleEnum.ASSISTANT.getValue().equals(replayTurn.getRole())) {
            return false;
        }
        if (CollUtil.isEmpty(replayTurn.getParts())) {
            return true;
        }
        return replayTurn.getParts().stream()
                .filter(part -> part != null && ConversationBlockTypeEnum.THINKING.getValue().equals(part.getType()))
                .noneMatch(part -> StrUtil.isNotBlank(part.getText()));
    }

    @Override
    public Page<ConversationTurnVO> listConversationTurnByPage(Long appId, int pageSize, LocalDateTime lastCreateTime, User loginUser) {
        if (appId == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "应用ID不能为空");
        }
        ThrowUtils.throwIf(pageSize <= 0 || pageSize > 50, ErrorCode.PARAM_ERROR, "分页参数错误");
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_FOUND_ERROR);
        App app = appMapper.selectOneById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        if (!app.getUserId().equals(loginUser.getId()) && !UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        ConversationTurnQueryRequest queryRequest = new ConversationTurnQueryRequest();
        queryRequest.setAppId(appId);
        queryRequest.setLastCreateTime(lastCreateTime);
        queryRequest.setPageNum(1);
        queryRequest.setPageSize(pageSize);
        return pageConversationTurnVO(queryRequest);
    }

    @Override
    public Page<ConversationTurnVO> pageConversationTurnVO(ConversationTurnQueryRequest queryRequest) {
        QueryWrapper queryWrapper = getQueryWrapper(queryRequest);
        Page<ConversationTurn> turnPage = this.page(Page.of(queryRequest.getPageNum(), queryRequest.getPageSize()), queryWrapper);
        Page<ConversationTurnVO> voPage = new Page<>(turnPage.getPageNumber(), turnPage.getPageSize(), turnPage.getTotalRow());
        List<ConversationTurnVO> records = new ArrayList<>();
        for (ConversationTurn turn : turnPage.getRecords()) {
            records.add(toVO(turn));
        }
        voPage.setRecords(records);
        return voPage;
    }

    private ConversationTurnVO toVO(ConversationTurn turn) {
        ConversationTurnVO vo = new ConversationTurnVO();
        vo.setId(turn.getId());
        vo.setAppId(turn.getAppId());
        vo.setRole(turn.getRole());
        vo.setMode(turn.getMode());
        vo.setBlocks(parseBlocks(turn.getContentJson()));
        vo.setPlainText(turn.getPlainText());
        vo.setUserId(turn.getUserId());
        vo.setCreatedAt(turn.getCreatedAt());
        vo.setUpdatedAt(turn.getUpdatedAt());
        return vo;
    }

    private ReplayTurn parseReplayTurn(String replayJson) {
        if (StrUtil.isBlank(replayJson)) {
            return null;
        }
        try {
            return objectMapper.readValue(replayJson, ReplayTurn.class);
        } catch (Exception e) {
            log.warn("解析 replayJson 失败: {}", e.getMessage());
            return null;
        }
    }

    private List<ConversationBlock> parseBlocks(String contentJson) {
        if (StrUtil.isBlank(contentJson)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(contentJson, new TypeReference<>() {
            });
        } catch (Exception e) {
            log.warn("解析 contentJson 失败: {}", e.getMessage());
            return List.of();
        }
    }

    private String writeValueAsString(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "序列化会话内容失败");
        }
    }

    private String projectPlainText(List<ConversationBlock> blocks) {
        if (CollUtil.isEmpty(blocks)) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (ConversationBlock block : blocks) {
            if (block == null || StrUtil.isBlank(block.getType())) {
                continue;
            }
            switch (block.getType()) {
                case "text", "thinking" -> appendLine(builder, block.getText());
                case "tool_call" -> appendLine(builder, "[工具] " + StrUtil.blankToDefault(block.getName(), "tool"));
                case "tool_result" -> appendLine(builder, block.getText());
                case "result" -> appendLine(builder, block.getSummary());
                case "context" -> appendLine(builder, renderContextSummary(block.getData()));
                default -> {
                }
            }
        }
        return builder.toString().trim();
    }

    private String renderContextSummary(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return "";
        }
        Map<String, Object> ordered = new LinkedHashMap<>(data);
        String elementTag = valueAsString(ordered.get("elementTag"));
        String cssSelector = valueAsString(ordered.get("cssSelector"));
        String containerTextSummary = valueAsString(ordered.get("containerTextSummary"));
        List<String> lines = new ArrayList<>();
        if (StrUtil.isNotBlank(elementTag)) {
            lines.add("标签: " + elementTag);
        }
        if (StrUtil.isNotBlank(cssSelector)) {
            lines.add("选择器: " + cssSelector);
        }
        if (StrUtil.isNotBlank(containerTextSummary)) {
            lines.add("区块摘要: " + containerTextSummary);
        }
        return String.join(" | ", lines);
    }

    private void appendLine(StringBuilder builder, String text) {
        if (StrUtil.isBlank(text)) {
            return;
        }
        if (!builder.isEmpty()) {
            builder.append('\n');
        }
        builder.append(text.trim());
    }

    private String valueAsString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
