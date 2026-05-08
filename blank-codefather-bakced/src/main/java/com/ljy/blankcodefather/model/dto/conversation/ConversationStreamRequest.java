package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class ConversationStreamRequest implements Serializable {

    private Long appId;

    private String mode;

    private List<ConversationBlock> blocks;
}
