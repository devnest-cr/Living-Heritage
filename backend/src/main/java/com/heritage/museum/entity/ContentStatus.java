package com.heritage.museum.entity;

import java.util.Map;
import java.util.Set;

import com.heritage.museum.exception.BusinessException;

/**
 * 内容状态（展品、传承人、展览共用）。合法流转集中写在 RULES 里，
 * Service 层修改状态前统一调用 checkTransitTo 校验。
 */
public enum ContentStatus {
    DRAFT("草稿"),
    PENDING("待审核"),
    PUBLISHED("已发布"),
    REJECTED("已驳回"),
    OFFLINE("已下架");

    private static final Map<ContentStatus, Set<ContentStatus>> RULES = Map.of(
            DRAFT, Set.of(PENDING),
            PENDING, Set.of(PUBLISHED, REJECTED),
            REJECTED, Set.of(DRAFT),
            // PUBLISHED → PENDING 为预留流转：目前已发布内容需先下架再修改，重新提交后审核台按版本快照对比差异
            PUBLISHED, Set.of(OFFLINE, PENDING),
            OFFLINE, Set.of(DRAFT));

    private final String label;

    ContentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean canTransitTo(ContentStatus target) {
        return RULES.getOrDefault(this, Set.of()).contains(target);
    }

    /** 非法流转时抛出 409。 */
    public void checkTransitTo(ContentStatus target) {
        if (!canTransitTo(target)) {
            throw BusinessException.conflict("当前状态为「" + label + "」，不能变为「" + target.label + "」");
        }
    }
}
