package com.heritage.museum.entity;

/**
 * 审核日志记录的操作类型。
 */
public enum AuditAction {
    SUBMIT("提交审核"),
    APPROVE("审核通过"),
    REJECT("审核驳回"),
    OFFLINE("下架");

    private final String label;

    AuditAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
