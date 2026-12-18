package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.User;

/**
 * 待审核列表中的一项。republish = true 表示这条内容以前发布过（下架或驳回后重新提交）。
 */
public record AuditTaskView(ContentType type, String typeLabel, Long contentId, String name,
        Long creatorId, String creatorName, int version, boolean republish, LocalDateTime submittedAt) {

    public static AuditTaskView of(ContentType type, AuditableContent c) {
        User u = c.getCreator();
        return new AuditTaskView(type, type.getLabel(), c.getId(), c.getName(),
                u.getId(), u.getNickname(), c.getVersion(), c.getPublishedAt() != null, c.getUpdatedAt());
    }
}
