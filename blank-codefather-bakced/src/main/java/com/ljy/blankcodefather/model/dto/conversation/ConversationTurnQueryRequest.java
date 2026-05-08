package com.ljy.blankcodefather.model.dto.conversation;

import com.ljy.blankcodefather.exception.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Data
public class ConversationTurnQueryRequest extends PageRequest implements Serializable {

    private Long id;

    private Long appId;

    private String messageType;

    private String plainText;

    private Long userId;

    private LocalDateTime lastCreateTime;
}
