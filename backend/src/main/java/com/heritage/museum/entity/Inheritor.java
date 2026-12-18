package com.heritage.museum.entity;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 非遗传承人档案。和展品共用「草稿 → 待审核 → 已发布」流程：保存草稿时只要求姓名，
 * 级别/地区/简介/生平在提交审核时校验。
 * items 是传承人传承的非遗项目（展品），关联表 item_inheritor 由传承人一侧维护，
 * 集合变动会让 version 自增，并发编辑和审核时的版本检查都能感知到。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "inheritor", indexes = {
        @Index(name = "idx_inheritor_status_published", columnList = "status, published_at"),
        @Index(name = "idx_inheritor_region", columnList = "region"),
        @Index(name = "idx_inheritor_creator", columnList = "creator_id")
})
public class Inheritor extends BaseEntity implements AuditableContent {

    @Column(nullable = false, length = 50)
    private String name;

    /** 代表性传承人级别 */
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private HeritageLevel level;

    /** 省级行政区名称，如“浙江省” */
    @Column(name = "region", length = 32)
    private String region;

    @Column(name = "birth_year")
    private Integer birthYear;

    /** 纯文本简介，列表卡片展示 */
    @Column(length = 500)
    private String summary;

    /** 富文本生平与技艺介绍，保存前已用 Jsoup 清洗 */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @ManyToMany
    @JoinTable(name = "item_inheritor",
            joinColumns = @JoinColumn(name = "inheritor_id"),
            inverseJoinColumns = @JoinColumn(name = "item_id"),
            indexes = @Index(name = "idx_item_inheritor_item", columnList = "item_id"))
    @OrderBy("id ASC")
    @Setter(AccessLevel.NONE)
    private Set<HeritageItem> items = new LinkedHashSet<>();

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
