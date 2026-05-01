package com.ljy.blankcodefather.model.dto.app;

import lombok.Data;

import java.io.Serializable;

/**
 * 应用创建请求
 */
@Data
public class AppAddRequest implements Serializable {

    private static final long serialVersionUID = 1L;




    /**
     * 应用初始化的 prompt（必填）
     */
    private String initPrompt;


}
