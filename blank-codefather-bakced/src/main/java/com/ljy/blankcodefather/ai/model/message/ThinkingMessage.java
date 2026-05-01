package com.ljy.blankcodefather.ai.model.message;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * AI 深度思考分片消息。
 * 仅用于后端内部流转，前端最终看到的是再次包装后的 ClientStreamMessage。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class ThinkingMessage extends StreamMessage {

    private String reasoning;

    public ThinkingMessage(String reasoning) {
        super(StreamMessageTypeEnum.THINKING.getValue());
        this.reasoning = reasoning;
    }
}
