package com.ljy.blankcodefather.service;

import com.ljy.blankcodefather.model.dto.app.*;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.model.entity.User;
import com.ljy.blankcodefather.ai.model.message.StreamMessage;
import reactor.core.publisher.Flux;

import java.util.List;

public interface AppService extends IService<App> {

    long addApp(AppAddRequest appAddRequest, User loginUser);

    boolean updateApp(AppUpdateRequest appUpdateRequest, User loginUser);

    boolean deleteApp(Long id, User loginUser);


    boolean adminUpdateApp(AppAdminUpdateRequest appAdminUpdateRequest);

    QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest);

    Flux<String> chatToGenCode(Long appId, String message, User loginUser);
    List<AppVO> getAppVOList(List<App> appList);
    AppVO getAppVO(App app);
    String deployApp(Long appId, User loginUser);

}
