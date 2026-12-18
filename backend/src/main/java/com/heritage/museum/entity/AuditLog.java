package com.heritage.museum.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 审核日志：记录提交、通过、驳回、下架，以及操作前后的状态。只增不改。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "audit_log", indexes = {
        @Index(name = "idx_audit_content", columnList = "content_type, content_id"),
        @Index(name = "idx_audit_operator", columnList = "operator_id"),
        @Index(name = "idx_audit_created", columnList = "created_at")
})
public class AuditLog extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false, length = 16)
    private ContentType contentType;

    @Column(name = "content_id", nullable = false)
    private Long contentId;

    /** 冗余保存操作时的内容名称：内容被删除或改名后日志仍然可读 */
    @Column(name = "content_name", nullable = false, length = 100)
    private String contentName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", nullable = false, length = 16)
    private ContentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16)
    private ContentStatus toStatus;

    @Column(length = 200)
    private String reason;

    /** 操作完成后内容的版本号，便于和版本快照对应 */
    @Column(name = "content_version", nullable = false)
    private int contentVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operator_id", nullable = false, updatable = false)
    private User operator;
}
