package com.ljy.blankcodefather.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.ai.codeType.AiCodeGenTypeRoutingFacade;
import com.ljy.blankcodefather.ai.AiCodeGeneratorFacade;
import com.ljy.blankcodefather.ai.model.core.handler.StreamHandlerExecutor;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.ai.model.parse.VisualEditMessageParser;
import com.ljy.blankcodefather.constant.AppConstant;
import com.ljy.blankcodefather.constant.UserConstant;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.exception.ThrowUtils;
import com.ljy.blankcodefather.model.dto.app.*;
import com.ljy.blankcodefather.model.dto.app.visual.VisualEditMessageParseResult;
import com.ljy.blankcodefather.model.dto.user.UserVO;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.model.enums.MessageTypeEnum;
import com.ljy.blankcodefather.service.ChatHistoryService;
import com.ljy.blankcodefather.service.UserService;
import com.ljy.blankcodefather.service.VisualEditService;
import com.ljy.blankcodefather.service.cover.DeployCoverAsyncService;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.mapper.AppMapper;
import com.ljy.blankcodefather.service.AppService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.io.File;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AppServiceImpl extends ServiceImpl<AppMapper, App>  implements AppService {

    @Resource
    private UserService userService;

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

    @Resource
    private AiCodeGenTypeRoutingFacade aiCodeGenTypeRoutingFacade;

    @Resource
    private ChatHistoryService chatHistoryService;


    @Resource
    StreamHandlerExecutor streamHandlerExecutor;

    @Resource
    private VisualEditService visualEditService;

    @Resource
    private VisualEditMessageParser visualEditMessageParser;

    /**
     * 封面生成单独放在异步服务里：
     * 1. deployApp 主流程可以先返回部署地址，减少用户等待时间
     * 2. 避免把截图、上传 COS 这类慢 IO 逻辑塞进当前 Service 继续膨胀
     */
    @Resource
    private DeployCoverAsyncService deployCoverAsyncService;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public long addApp(AppAddRequest appAddRequest, User loginUser) {
        if (appAddRequest == null || loginUser == null || loginUser.getId() == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        if (StrUtil.isBlank(appAddRequest.getInitPrompt())) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "initPrompt 不能为空");
        }
        App app = new App();
        BeanUtil.copyProperties(appAddRequest, app);
        app.setUserId(loginUser.getId());
        if (StrUtil.isBlank(app.getAppName())) {
            app.setAppName(appAddRequest.getInitPrompt().substring(0, Math.min(appAddRequest.getInitPrompt().length(), 12)));
        }
        if (app.getPriority() == null) {
            app.setPriority(0);
        }
        CodeGenTypeEnum selectedCodeGenType = aiCodeGenTypeRoutingFacade.routeCodeGenType(appAddRequest.getInitPrompt());
        app.setCodeGenType(selectedCodeGenType.getValue());
        boolean result = this.save(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return app.getId();
    }

    @Override
    public boolean updateApp(AppUpdateRequest appUpdateRequest, User loginUser) {
        if (appUpdateRequest == null || appUpdateRequest.getId() == null || loginUser == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        if (StrUtil.isBlank(appUpdateRequest.getAppName())) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "应用名称不能为空");
        }

        long id = appUpdateRequest.getId();
        App oldApp = this.getById(id);
        if (oldApp == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }

        // 进本人可更新
        if (!oldApp.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        App app = new App();
        app.setId(appUpdateRequest.getId());
        app.setAppName(appUpdateRequest.getAppName());
        //设置编辑时间
        app.setEditTime(LocalDateTime.now());

        boolean result = this.updateById(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteApp(Long id, User loginUser) {
        // 判断是否存在
        App oldApp = this.getById(id);
        if (oldApp == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }

        // 进本人可删除或管理员
        if (!oldApp.getUserId().equals(loginUser.getId()) && !UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        chatHistoryService.deleteChatHistoryByAppId(id);
        return this.removeById(id);
    }


    @Override
    public boolean adminUpdateApp(AppAdminUpdateRequest appAdminUpdateRequest) {
        if (appAdminUpdateRequest == null || appAdminUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        Long id = appAdminUpdateRequest.getId();
        // 判断是否存在
        App oldApp = this.getById(id);
        if (oldApp == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }
        App app = new App();
        BeanUtil.copyProperties(appAdminUpdateRequest, app);
        // 设置编辑时间
        app.setEditTime(LocalDateTime.now());
        return this.updateById(app);
    }

    @Override
    public QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest) {
        if (appQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "请求参数为空");
        }
        Long id = appQueryRequest.getId();
        String appName = appQueryRequest.getAppName();
        String cover = appQueryRequest.getCover();
        String initPrompt = appQueryRequest.getInitPrompt();
        String codeGenType = appQueryRequest.getCodeGenType();
        String deployKey = appQueryRequest.getDeployKey();
        Integer priority = appQueryRequest.getPriority();
        Long userId = appQueryRequest.getUserId();
        String sortedField = appQueryRequest.getSortedField();
        String sortOrder = appQueryRequest.getSortOrder();
        return QueryWrapper.create()
                .eq("id", id)
                .eq("priority", priority)
                .eq("userId", userId)
                .eq("codeGenType", codeGenType)
                .eq("deployKey", deployKey)
                .like("appName", appName)
                .like("cover", cover)
                .like("initPrompt", initPrompt)
                .orderBy(sortedField, "ascend".equals(sortOrder));
    }


    @Override
    public AppVO getAppVO(App app) {
        if (app == null) {
            return null;
        }
        AppVO appVO = new AppVO();
        BeanUtils.copyProperties(app, appVO);
        Long userId = app.getUserId();
        if (userId != null) {

            User user = userService.getById(userId);
            UserVO userVO = userService.getUserVO(user);
            appVO.setUser(userVO);
        }
        return appVO;
    }


    @Override
    public List<AppVO> getAppVOList(List<App> appList) {
        if (CollUtil.isEmpty(appList)) {
            return new ArrayList<>();
        }
        // 获取所有app的用户Id集合,转成流方便链式处理
        Set<Long> userIds = appList.stream().map(App::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());

        // 根据这个集合一次性查询User数据库获得User列表,并建立Id ——> UserVO的映射关系
        /** 避免n+1问题 */
        Map<Long, UserVO> userVOMap = userService.listByIds(userIds).stream().collect(Collectors.toMap(User::getId, userService::getUserVO));


        // 后续操作跟数据库再无关系, 只需要根据appList的userId提取UserVOMap对应的脱敏实体类就行了
        return appList.stream().map(app -> {
            AppVO appVO = new AppVO();
            BeanUtils.copyProperties(app, appVO);
            UserVO userVO = userVOMap.get(app.getUserId());
            appVO.setUser(userVO);
            return appVO;
        }).collect(Collectors.toList());
    }

    @Override
    public Flux<String> chatToGenCode(Long appId, String message, User loginUser) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAM_ERROR, "应用Id不能为空");
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAM_ERROR, "用户消息不能为空");
        App app = this.getById(appId);

        Long userId = loginUser.getId();
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR);
        if(!app.getUserId().equals(loginUser.getId()))
        {
           throw  new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        // 协议解析: visualEdit - 是否是编辑组件操作, invalid - 如果协议存在, 是否为有效编辑协议
        VisualEditMessageParseResult parseResult = visualEditMessageParser.parse(message);


        if (parseResult.invalid()) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, parseResult.errorMessage());
        }

        // 组件操作
        if (parseResult.visualEdit()) {
            chatHistoryService.addChatHistory(
                    appId, MessageTypeEnum.USER.getValue(), message, null, userId);
            return visualEditService.editAppComponent(app, parseResult.context(), parseResult.cleanUserMessage(), loginUser);
        }

        Long userMessageId = chatHistoryService.addChatHistory(appId, MessageTypeEnum.USER.getValue(), message, null, userId);
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(app.getCodeGenType());

        // 调用ai生成代码 -> 流式
        Flux<String> code = aiCodeGeneratorFacade.generateAndSaveCodeStream(message, codeGenTypeEnum, appId, userMessageId, userId);

        // 调用流处理器处理流: 包括 持久化数据库, 编译vue项目, 包装成特定格式并返回给前端
        return streamHandlerExecutor.doExecute(code, chatHistoryService, appId, loginUser, codeGenTypeEnum);
    }


    @Override
    public String deployApp(Long appId, User loginUser) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAM_ERROR, "应用Id不能为空");
        ThrowUtils.throwIf(loginUser== null, ErrorCode.PARAM_ERROR, "用户未登录!");

        // 查询 应用信息
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");

        // 仅当前用户可部署应用
        if(!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限部署该应用");
        }

        String deployKey = app.getDeployKey();
        if (StrUtil.isBlank(deployKey))
        {
            // TODO: deployKey 可能存在重复，不过概率很小,考虑后续优化
           deployKey = RandomUtil.randomString(6);
        }

        String codeGenType = app.getCodeGenType();
        String sourceDirName = codeGenType + "_" +  appId;


        // 生成写入目录
        String sourceDirPath = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + sourceDirName;
        // 生成部署目录
        String deployDirPath = AppConstant.CODE_DEPLOY_ROOT_DIR + File.separator +deployKey;

        // Vue项目要在静态的dist 目录下
        File sourceDir = resolveDeploySourceDir(sourceDirPath, codeGenType);
        File deployDir = new File(deployDirPath);
        if (!sourceDir.exists()|| !sourceDir.isDirectory()) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "该应用代码未生成");
        }

       try {
            FileUtil.mkdir(deployDir);
            FileUtil.clean(deployDir);
            FileUtil.copyContent(sourceDir, deployDir,  true);
       }
       catch (Exception e) {
           throw new BusinessException(ErrorCode.SYSTEM_ERROR, "部署失败");
       }
        // 更新app部署信息:
        App updateApp = new App();
        updateApp.setId(appId);
        updateApp.setDeployKey(deployKey);
        updateApp.setDeployedTime(LocalDateTime.now());

        boolean updateResult= this.updateById(updateApp);
        ThrowUtils.throwIf(!updateResult, ErrorCode.OPERATION_ERROR, "更新应用部署信息失败");

        // 返回可访问的URL
        String deployUrl = String.format("%s/%s/", AppConstant.CODE_DEPLOY_HOST, deployKey);

        // 这里故意只负责“发起”异步任务，不等待封面生成结果。
        // 这样部署接口的职责仍然是：部署成功后尽快返回访问地址。
        // 封面稍后由异步服务自己使用内部预览地址截图、上传并回填到数据库。
        deployCoverAsyncService.generateAndUpdateCover(appId, deployKey, codeGenType);
        return deployUrl;
    }

    /**
     * Vue 项目优先部署构建产物 dist，确保访问根路径时拿到的是可直接运行的静态文件。
     */
    private File resolveDeploySourceDir(String sourceDirPath, String codeGenType) {
        File sourceDir = new File(sourceDirPath);
        if (!CodeGenTypeEnum.VUE_PROJECT.getValue().equals(codeGenType)) {
            return sourceDir;
        }

        File distDir = new File(sourceDir, "dist");
        if (distDir.exists() && distDir.isDirectory()) {
            return distDir;
        }
        return sourceDir;
    }
}
