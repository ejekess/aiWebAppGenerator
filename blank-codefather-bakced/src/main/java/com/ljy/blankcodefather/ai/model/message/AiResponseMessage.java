package com.ljy.blankcodefather.ai.model.message;


import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 工具执行结果
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class AiResponseMessage extends StreamMessage{
    private String result;

    public AiResponseMessage(String result) {
        super(StreamMessageTypeEnum.AI_RESPONSE.getValue());
        this.result = result;
    }
}
