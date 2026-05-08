package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ConversationTurnVO implements Serializable {

    private Long id;

    private Long appId;

    private String role;

    private String mode;

    private List<ConversationBlock> blocks;

    private String plainText;

    private Long userId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
