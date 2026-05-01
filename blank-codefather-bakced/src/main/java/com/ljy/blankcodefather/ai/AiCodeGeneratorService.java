package com.ljy.blankcodefather.ai;

import com.ljy.blankcodefather.ai.model.HtmlCodeResult;
import com.ljy.blankcodefather.ai.model.MultiFileCodeResult;
import dev.langchain4j.service.*;
import reactor.core.publisher.Flux;

public interface AiCodeGeneratorService {
    String generateCode(String userMessage);

    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    HtmlCodeResult generateHtmlCode(String userMessage);

    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    MultiFileCodeResult generateMultiFileCode(String userMessage);

    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    Flux<String> generateHtmlCodeStream(String userMessage);

    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    Flux<String> generateMultiFileCodeStream(String userMessage);


    @SystemMessage(fromResource = "prompt/codegen-vue-project-system-prompt.txt")
    TokenStream generateVueProjectCodeStream(@MemoryId Long appId, @UserMessage String userMessage);



    /**
     * 页面片段级可视化编辑专用 AI 服务。
     * 这里改成“模型决策 + 本地工具执行”的模式：
     * - 本地代码固定负责会话、安全边界、回滚
     * - 模型通过工具决定读取哪些文件、如何修改、何时刷新预览
     */
    @SystemMessage(fromResource = "prompt/visual-edit-system-prompt.txt")
    @UserMessage("{{prompt}}")
    TokenStream generateEditCodeStream(@MemoryId Long appId, @V("prompt") String userMessage);
}
