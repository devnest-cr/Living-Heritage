package com.heritage.museum.entity;

/** 评论状态：发布后直接显示，审核员/管理员可以隐藏。 */
public enum CommentStatus {

    VISIBLE("显示中"),
    HIDDEN("已隐藏");

    private final String label;

    CommentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
