package com.ljy.blankcodefather.service;

import com.ljy.blankcodefather.model.dto.app.visual.VisualEditContext;
import com.ljy.blankcodefather.model.entity.App;
import com.ljy.blankcodefather.model.entity.User;
import reactor.core.publisher.Flux;

/**
 * 页面片段级可视化编辑服务。
 */
public interface VisualEditService {

    Flux<String> editAppComponent(App app, VisualEditContext context, String userMessage, User loginUser);
}
