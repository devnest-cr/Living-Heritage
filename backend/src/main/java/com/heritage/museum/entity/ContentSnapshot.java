package com.heritage.museum.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 版本快照：每次审核通过时把参与审核的字段序列化成 JSON 保存。
 * 重新提交审核时，审核台用当前内容和最近一份快照逐字段对比，只看改动的部分。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "content_snapshot", uniqueConstraints = @UniqueConstraint(name = "uk_snapshot_content_no",
        columnNames = {"content_type", "content_id", "snapshot_no"}))
public class ContentSnapshot extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false, length = 16)
    private ContentType contentType;

    @Column(name = "content_id", nullable = false)
    private Long contentId;

    /** 同一内容内从 1 开始递增 */
    @Column(name = "snapshot_no", nullable = false)
    private int snapshotNo;

    @Column(name = "content_version", nullable = false)
    private int contentVersion;

    /** 字段标签 → 文本值的 JSON 对象，按展示顺序 */
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String data;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auditor_id", nullable = false, updatable = false)
    private User auditor;
}
