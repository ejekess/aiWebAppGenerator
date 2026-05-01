package com.ljy.blankcodefather.ai;

import com.ljy.blankcodefather.ai.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class AiCodeGeneratorFacadeTest {
       @Resource
       private AiCodeGeneratorFacade aiCodeGeneratorFacade;


}