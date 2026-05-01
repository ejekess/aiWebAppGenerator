package com.ljy.blankcodefather.model.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户添加请求
 *
 * @author blank for ljy
 */
@Data
public class UserAddRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 账号
     */
    private String userAccount;

    /**
     * 密码
     */
    private String userPassword;


    /**
     * 用户昵称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String userAvatar;

    /**
     * 用户简介
     */
    private String userProfile;

    /**
     * 用户角色：user/admin/ban
     */
    private String userRole;
}