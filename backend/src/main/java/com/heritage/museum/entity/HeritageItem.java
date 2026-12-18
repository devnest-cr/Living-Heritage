package com.heritage.museum.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 非遗展品。保存草稿时只要求名称，分类/级别/地区/简介/详情在提交审核时校验。
 * status 只能按 ContentStatus 的转移规则修改；version 为乐观锁，防止并发编辑或审核互相覆盖。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "heritage_item", indexes = {
        @Index(name = "idx_item_status_published", columnList = "status, published_at"),
        @Index(name = "idx_item_category", columnList = "category_id"),
        @Index(name = "idx_item_region", columnList = "region"),
        @Index(name = "idx_item_creator", columnList = "creator_id")
})
public class HeritageItem extends BaseEntity implements AuditableContent {

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private HeritageLevel level;

    /** 省级行政区名称，如“浙江省”，用于筛选和非遗地图 */
    @Column(name = "region", length = 32)
    private String region;

    /** 纯文本简介，列表卡片展示 */
    @Column(length = 500)
    private String summary;

    /** 富文本详情，保存前已用 Jsoup 清洗 */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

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
