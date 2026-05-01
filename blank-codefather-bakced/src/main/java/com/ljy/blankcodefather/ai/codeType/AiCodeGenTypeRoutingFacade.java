package com.ljy.blankcodefather.ai.codeType;

import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.ljy.blankcodefather.exception.ThrowUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

/**
 * AI 智能路由门面，优先使用模型判断，失败时回退到本地规则。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AiCodeGenTypeRoutingFacade {

    private static final List<String> COMPLEX_KEYWORDS = List.of(
            "管理系统", "后台", "dashboard", "登录", "权限", "状态管理", "store", "router",
            "路由", "电商", "订单", "用户管理", "商品管理", "表单", "图表", "工作台",
            "仪表盘", "组件库", "交互", "数据管理", "多模块", "后台管理", "管理端"
    );

    private static final List<String> MULTI_PAGE_KEYWORDS = List.of(
            "多页面", "多个页面", "官网", "公司官网", "企业官网", "首页", "关于我们", "联系我们",
            "产品页", "产品介绍", "服务页", "博客", "文章列表", "详情页", "导航栏", "菜单"
    );

    private final AiCodeGenTypeRoutingService aiCodeGenTypeRoutingService;

    public CodeGenTypeEnum routeCodeGenType(String userPrompt) {
        ThrowUtils.throwIf(StrUtil.isBlank(userPrompt), ErrorCode.PARAM_ERROR, "初始化 prompt 不能为空");
        try {
            CodeGenTypeEnum selectedType = aiCodeGenTypeRoutingService.routeCodeGenType(userPrompt);
            if (selectedType != null) {
                return selectedType;
            }
            log.warn("AI 智能路由返回空结果，使用本地规则回退");
        } catch (Exception e) {
            log.warn("AI 智能路由失败，使用本地规则回退", e);
        }
        return fallbackRoute(userPrompt);
    }

    CodeGenTypeEnum fallbackRoute(String userPrompt) {
        String normalizedPrompt = StrUtil.blankToDefault(userPrompt, "").toLowerCase(Locale.ROOT);

        if (containsAny(normalizedPrompt, COMPLEX_KEYWORDS)) {
            return CodeGenTypeEnum.VUE_PROJECT;
        }
        if (containsAny(normalizedPrompt, MULTI_PAGE_KEYWORDS)) {
            return CodeGenTypeEnum.MULTI_FILE;
        }
        if (normalizedPrompt.length() >= 80) {
            return CodeGenTypeEnum.VUE_PROJECT;
        }
        return CodeGenTypeEnum.HTML;
    }

    private boolean containsAny(String text, List<String> keywords) {
        return keywords.stream().anyMatch(text::contains);
    }
}
