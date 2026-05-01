package com.ljy.blankcodefather.ai.codeType;

import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;

/**
 * AI 代码生成类型智能路由服务
 */
public interface AiCodeGenTypeRoutingService {

    /**
     * 根据用户需求选择最适合的代码生成类型
     *
     * @param userPrompt 用户需求
     * @return 推荐的生成类型
     */
    @SystemMessage(fromResource = "prompt/codegen-routing-system-prompt.txt")
    CodeGenTypeEnum routeCodeGenType(@UserMessage String userPrompt);
}
