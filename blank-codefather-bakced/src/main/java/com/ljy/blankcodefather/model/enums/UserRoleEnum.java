package com.ljy.blankcodefather.model.enums;

import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户角色枚举类
 *
 * @author blank for ljy
 */
@Getter
public enum UserRoleEnum {

    /**
     * 普通用户
     */
    USER( "用户","user"),

    /**
     * 管理员
     */
    ADMIN("管理员", "admin"),

    /**
     * 被禁用用户
     */
    BAN( "被禁用用户", "ban");

    private final String text;

    private final String value;

    // 用于根据value快速查找枚举值
    private static final Map<String, UserRoleEnum> VALUE_MAP = new HashMap<>();

    static {
        for (UserRoleEnum role : values()) {
            VALUE_MAP.put(role.value, role);
        }
    }

    UserRoleEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }

    /**
     * 根据value获取枚举值
     *
     * @param value 角色值
     * @return 对应的枚举值，若不存在则返回null
     */
    public static UserRoleEnum getEnumByValue(String value) {
        return VALUE_MAP.get(value);
    }

    /**
     * 检查value是否有效
     *
     * @param value 角色值
     * @return 是否有效
     */
    public static boolean isValid(String value) {
        return VALUE_MAP.containsKey(value);
    }

}
