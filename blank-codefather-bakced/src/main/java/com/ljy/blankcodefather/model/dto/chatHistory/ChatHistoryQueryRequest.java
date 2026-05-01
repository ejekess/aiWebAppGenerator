package com.ljy.blankcodefather.model.dto.chatHistory;

import com.ljy.blankcodefather.exception.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class ChatHistoryQueryRequest extends PageRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long appId;

    private String message;

    private String massageType;

    private Long userId;


    /** TODO:
     * 父消息id
     */
    private Long parentId;

    /** 游标查询
     *  用于分页查询，只返回小于该时间戳的数据
     */
    private LocalDateTime lastCreateTime;
}
