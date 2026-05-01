package com.ljy.blankcodefather.ai;

import com.ljy.blankcodefather.ai.model.HtmlCodeResult;
import com.ljy.blankcodefather.ai.model.MultiFileCodeResult;
import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import com.ljy.blankcodefather.ai.model.message.AiResponseMessage;
import com.ljy.blankcodefather.ai.model.message.StreamMessage;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;


@SpringBootTest
class AiCodeGeneratorServiceTest {

    @Resource
    private AiCodeGeneratorService aiCodeGeneratorService;

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;
    @Test
    void generateHtmlCode() {
        HtmlCodeResult code = aiCodeGeneratorService.generateHtmlCode("请做一个有关Langchain4j的Spring boot版本的介绍的小网页");
        Assertions.assertNotNull(code);
    }

    @Test
    void generateMultiFileCode() {
        MultiFileCodeResult code = aiCodeGeneratorService.generateMultiFileCode("请做一个有关Langchain4j的Spring boot版本的介绍的小网页");
        Assertions.assertNotNull(code);
    }


    @Test
    void generateVueProjectCodeStream() {



        Flux<String> codeStream = aiCodeGeneratorFacade.generateAndSaveCodeStream(
                "简单的任务记录网站，总代码量不超过 200 行",
                CodeGenTypeEnum.VUE_PROJECT, 999L, 1L , 1L);

        // 阻塞等待所有数据收集完成
        List<String> result = codeStream.collectList().block();

        // 验证结果
        Assertions.assertNotNull(result);

    }
}



