package com.heritage.museum.entity;

/**
 * 需要审核的内容类型。三类内容共用 ContentStatus 状态机和同一套审核流程，
 * 审核日志和版本快照用 (contentType, contentId) 定位具体内容。
 */
public enum ContentType {
    ITEM("展品"),
    INHERITOR("传承人"),
    EXHIBITION("展览");

    private final String label;

    ContentType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
