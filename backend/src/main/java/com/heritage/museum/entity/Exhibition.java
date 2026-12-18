package com.heritage.museum.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 专题展览（线上策展）。审核流程和展品一致：保存草稿时只要求名称，简介/正文/展品在提交审核时校验。
 * 展品编排保存在 exhibition_item 表，按 sortOrder 排序，随展览一起保存和删除。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exhibition", indexes = {
        @Index(name = "idx_exhibition_status_published", columnList = "status, published_at"),
        @Index(name = "idx_exhibition_creator", columnList = "creator_id")
})
public class Exhibition extends BaseEntity implements AuditableContent {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 100)
    private String subtitle;

    /** 纯文本简介，列表卡片展示 */
    @Column(length = 500)
    private String summary;

    /** 富文本前言/叙事正文，保存前已用 Jsoup 清洗 */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    /** 展期，都可以为空；endDate 为空表示长期展出 */
    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @OneToMany(mappedBy = "exhibition", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    @Setter(AccessLevel.NONE)
    private List<ExhibitionItem> items = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ContentStatus status = ContentStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creator_id", nullable = false, updatable = false)
    private User creator;

    /** 浏览量：用 UPDATE 语句原子自增，不经过实体，因此不触发乐观锁、不改 updatedAt */
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(nullable = false)
    private long viewCount = 0;

    /** 发布时间，审核通过时写入；为 null 表示从未发布过 */
    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Version
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(nullable = false)
    private int version;
}
