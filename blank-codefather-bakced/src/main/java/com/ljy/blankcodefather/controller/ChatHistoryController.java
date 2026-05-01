package com.ljy.blankcodefather.controller;

import com.ljy.blankcodefather.annotation.AuthCheck;
import com.ljy.blankcodefather.constant.UserConstant;
import com.ljy.blankcodefather.exception.BaseResponse;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.exception.ResultUtils;
import com.ljy.blankcodefather.exception.ThrowUtils;
import com.ljy.blankcodefather.model.dto.chatHistory.ChatHistoryQueryRequest;
import com.ljy.blankcodefather.model.entity.ChatHistory;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.service.ChatHistoryService;
import com.ljy.blankcodefather.service.UserService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/chatHistory")
public class ChatHistoryController {

    @Resource
    private ChatHistoryService chatHistoryService;

    @Resource
    private UserService userService;




    @PostMapping("admin/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<ChatHistory>> listChatHistoryByPageForAdmin(@RequestBody ChatHistoryQueryRequest chatHistoryQueryRequest) {
        ThrowUtils.throwIf(chatHistoryQueryRequest == null, ErrorCode.PARAM_ERROR);
        long pageNum = chatHistoryQueryRequest.getPageNum();
        long pageSize = chatHistoryQueryRequest.getPageSize();
        QueryWrapper queryWrapper = chatHistoryService.getQueryWrapper(chatHistoryQueryRequest);

        Page<ChatHistory> chatHistoryPage = chatHistoryService.page(Page.of(pageNum, pageSize), queryWrapper);
        return ResultUtils.success(chatHistoryPage);
    }

    /**
     *  分页获取某个应用的对话记录（游标查询)
     * @param appId
     * @param pageSize
     * @param lastCreateTime
     * @param request
     * @return
     */
    @GetMapping("/app/{appId}")
    public BaseResponse<Page<ChatHistory>> listChatHistoryByPage(@PathVariable Long appId, @RequestParam(defaultValue = "10")int pageSize, @RequestParam(required = false)LocalDateTime lastCreateTime, HttpServletRequest request) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAM_ERROR);
        User loginUser = userService.getLoginUser(request);

        Page<ChatHistory> chatHistoryPage = chatHistoryService.listChatHistoryByPage(appId, pageSize, lastCreateTime,loginUser);
        return  ResultUtils.success(chatHistoryPage);
    }



}
