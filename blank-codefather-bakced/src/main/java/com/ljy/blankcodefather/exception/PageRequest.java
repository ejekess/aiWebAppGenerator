package com.ljy.blankcodefather.exception;

import lombok.Data;

@Data
public class PageRequest {

    /**
     * 页码
     */
    private int pageNum = 1;
    /**
     * 页大小
     */
    private int pageSize = 10;

    /**
     * 排序字段
     */
    private String sortedField;

    private String sortOrder = "descend";

}
