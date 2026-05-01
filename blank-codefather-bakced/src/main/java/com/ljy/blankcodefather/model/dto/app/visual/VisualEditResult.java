package com.ljy.blankcodefather.model.dto.app.visual;

import lombok.Data;

import java.util.List;

/**
 * 可视化编辑操作的结果汇总。
 * 替代原先 {@code Map<String, Object>} 的松散结构，提供类型安全的字段访问。
 */
@Data
public class VisualEditResult {

    /** 本次编辑中被修改过的文件路径列表 */
    private List<String> editedFilePaths;

    /** 操作是否成功 */
    private boolean success;

    /** 状态：success / failed / rolled_back / rollback_failed */
    private String status;

    /** 用户友好的中文摘要说明 */
    private String summary;
}
