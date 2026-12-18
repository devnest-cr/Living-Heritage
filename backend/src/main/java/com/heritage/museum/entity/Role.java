package com.heritage.museum.entity;

/**
 * 系统角色。未登录的游客没有角色，只能访问公开接口。
 */
public enum Role {
    /** 注册用户：收藏、评论、预约参观 */
    USER("注册用户"),
    /** 内容编辑：录入展品/传承人/展览、上传媒体、提交审核 */
    EDITOR("内容编辑"),
    /** 审核员：审核通过/驳回、下架 */
    AUDITOR("审核员"),
    /** 系统管理员：用户与角色、分类字典、预约时段、统计 */
    ADMIN("系统管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
