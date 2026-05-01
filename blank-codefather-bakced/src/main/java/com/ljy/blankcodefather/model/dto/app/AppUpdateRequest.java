package com.ljy.blankcodefather.model.dto.app;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户更新应用请求（当前仅支持应用名称）
 */
@Data
public class AppUpdateRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 应用 id
     */
    private Long id;

    /**
     * 应用名称
     */
    private String appName;
}
