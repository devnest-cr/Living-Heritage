package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.AuditLog;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.User;

/** 审核日志。 */
public record AuditLogView(Long id, ContentType type, String typeLabel, Long contentId, String contentName,
        AuditAction action, String actionLabel,
        ContentStatus fromStatus, String fromStatusLabel, ContentStatus toStatus, String toStatusLabel,
        String reason, int contentVersion, Long operatorId, String operatorName, LocalDateTime createdAt) {

    public static AuditLogView from(AuditLog l) {
        User op = l.getOperator();
        return new AuditLogView(l.getId(), l.getContentType(), l.getContentType().getLabel(),
                l.getContentId(), l.getContentName(),
                l.getAction(), l.getAction().getLabel(),
                l.getFromStatus(), l.getFromStatus().getLabel(), l.getToStatus(), l.getToStatus().getLabel(),
                l.getReason(), l.getContentVersion(), op.getId(), op.getNickname(), l.getCreatedAt());
    }
}
