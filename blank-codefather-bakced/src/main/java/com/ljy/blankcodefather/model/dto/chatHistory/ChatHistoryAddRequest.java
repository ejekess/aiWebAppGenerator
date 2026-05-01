package com.ljy.blankcodefather.model.dto.chatHistory;

import lombok.Data;

import java.io.Serializable;

@Data
public class ChatHistoryAddRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long appId;

    private String massageType;

    private String message;

    private Long parentId;
}
