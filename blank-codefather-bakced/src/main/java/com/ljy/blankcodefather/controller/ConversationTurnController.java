package com.ljy.blankcodefather.controller;

import com.ljy.blankcodefather.annotation.AuthCheck;
import com.ljy.blankcodefather.constant.UserConstant;
import com.ljy.blankcodefather.exception.BaseResponse;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.exception.ResultUtils;
import com.ljy.blankcodefather.exception.ThrowUtils;
import com.ljy.blankcodefather.model.dto.conversation.ConversationTurnQueryRequest;
import com.ljy.blankcodefather.model.dto.conversation.ConversationTurnVO;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.service.ConversationTurnService;
import com.ljy.blankcodefather.service.UserService;
import com.mybatisflex.core.paginate.Page;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/conversationTurn")
public class ConversationTurnController {

    @Resource
    private ConversationTurnService conversationTurnService;

    @Resource
    private UserService userService;

    @PostMapping("admin/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<ConversationTurnVO>> listConversationTurnByPageForAdmin(@RequestBody ConversationTurnQueryRequest queryRequest) {
        ThrowUtils.throwIf(queryRequest == null, ErrorCode.PARAM_ERROR);
        return ResultUtils.success(conversationTurnService.pageConversationTurnVO(queryRequest));
    }

    @GetMapping("/app/{appId}")
    public BaseResponse<Page<ConversationTurnVO>> listConversationTurnByPage(@PathVariable Long appId,
                                                                              @RequestParam(defaultValue = "10") int pageSize,
                                                                              @RequestParam(required = false) LocalDateTime lastCreateTime,
                                                                              HttpServletRequest request) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAM_ERROR);
        User loginUser = userService.getLoginUser(request);
        Page<ConversationTurnVO> page = conversationTurnService.listConversationTurnByPage(appId, pageSize, lastCreateTime, loginUser);
        return ResultUtils.success(page);
    }
}
