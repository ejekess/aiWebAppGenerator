package com.ljy.blankcodefather.ai.model.enums;

import lombok.Data;
import lombok.Getter;
import org.apache.commons.lang3.ObjectUtils;



@Getter
public enum CodeGenTypeEnum {
    HTML("原生HTML模式", "html"),
    MULTI_FILE("原生多文件模式", "multi-file"),
    VUE_PROJECT("Vue项目模式", "vue_project");


    private final String text;
    private final String value;

    CodeGenTypeEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }

    public static  CodeGenTypeEnum getEnumByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (CodeGenTypeEnum valueEnum : CodeGenTypeEnum.values()) {
            if (valueEnum.value.equals(value)) {
                return valueEnum;
            }
        }
        return null;
    }

}
