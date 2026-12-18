package com.heritage.museum.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;

/**
 * 审核台详情：当前内容与最近一份版本快照的逐字段对比，以及这条内容的审核记录。
 * lastSnapshotNo 为 null 表示首次审核，此时 fields 中 before 均为 null、changed 均为 false。
 */
public record AuditDetailView(ContentType type, String typeLabel, Long contentId, String name,
        ContentStatus status, String statusLabel, int version,
        Long creatorId, String creatorName, LocalDateTime updatedAt, LocalDateTime publishedAt,
        Integer lastSnapshotNo, LocalDateTime lastSnapshotAt,
        List<FieldDiff> fields, List<AuditLogView> history) {
}
