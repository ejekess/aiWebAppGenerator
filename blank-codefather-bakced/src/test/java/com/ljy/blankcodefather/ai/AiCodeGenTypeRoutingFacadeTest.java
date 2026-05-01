package com.ljy.blankcodefather.ai;

import com.ljy.blankcodefather.ai.codeType.AiCodeGenTypeRoutingFacade;
import com.ljy.blankcodefather.ai.codeType.AiCodeGenTypeRoutingService;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiCodeGenTypeRoutingFacadeTest {

    @Mock
    private AiCodeGenTypeRoutingService aiCodeGenTypeRoutingService;

    @Test
    void shouldUseAiRoutingResultWhenAvailable() {
        AiCodeGenTypeRoutingFacade facade = new AiCodeGenTypeRoutingFacade(aiCodeGenTypeRoutingService);
        when(aiCodeGenTypeRoutingService.routeCodeGenType("做一个简洁的个人主页")).thenReturn(CodeGenTypeEnum.HTML);

        CodeGenTypeEnum result = facade.routeCodeGenType("做一个简洁的个人主页");

        assertEquals(CodeGenTypeEnum.HTML, result);
    }

    @Test
    void shouldFallbackToVueProjectWhenAiRoutingFailsForComplexPrompt() {
        AiCodeGenTypeRoutingFacade facade = new AiCodeGenTypeRoutingFacade(aiCodeGenTypeRoutingService);
        when(aiCodeGenTypeRoutingService.routeCodeGenType("做一个电商管理系统，包含用户管理、商品管理、订单管理，需要登录权限、路由和状态管理"))
                .thenThrow(new RuntimeException("mock routing failure"));

        CodeGenTypeEnum result = facade.routeCodeGenType("做一个电商管理系统，包含用户管理、商品管理、订单管理，需要登录权限、路由和状态管理");

        assertEquals(CodeGenTypeEnum.VUE_PROJECT, result);
    }

    @Test
    void shouldFallbackToMultiFileForCompanySitePrompt() {
        AiCodeGenTypeRoutingFacade facade = new AiCodeGenTypeRoutingFacade(aiCodeGenTypeRoutingService);
        when(aiCodeGenTypeRoutingService.routeCodeGenType("做一个公司官网，包含首页、产品介绍、关于我们和联系我们"))
                .thenThrow(new RuntimeException("mock routing failure"));

        CodeGenTypeEnum result = facade.routeCodeGenType("做一个公司官网，包含首页、产品介绍、关于我们和联系我们");

        assertEquals(CodeGenTypeEnum.MULTI_FILE, result);
    }
}
