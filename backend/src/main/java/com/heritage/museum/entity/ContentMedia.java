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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 内容与媒体文件的通用关联（展品、传承人、展览）。
 * 一个内容对同一个文件只有一行，三个标记可以同时成立：
 * 作为封面、在图集中（sortOrder 非空）、被富文本详情引用。三个标记都不成立时删除该行，
 * 同时把文件的引用数减一。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "content_media",
        uniqueConstraints = @UniqueConstraint(name = "uk_content_media",
                columnNames = {"content_type", "content_id", "media_id"}),
        indexes = {
                @Index(name = "idx_content_media_content", columnList = "content_type, content_id"),
                @Index(name = "idx_content_media_media", columnList = "media_id")
        })
public class ContentMedia extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false, length = 16, updatable = false)
    private ContentType contentType;

    @Column(name = "content_id", nullable = false, updatable = false)
    private Long contentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false, updatable = false)
    private MediaFile media;

    /** 是否为封面图，每个内容最多一张，必须是图片 */
    @Column(nullable = false)
    private boolean cover;

    /** 在图集中的位置（从 0 开始）；null 表示不在图集中 */
    private Integer sortOrder;

    /** 是否被富文本详情引用（保存详情时按正文里的 /api/media/{id} 链接同步） */
    @Column(nullable = false)
    private boolean inContent;

    public ContentMedia(ContentType contentType, Long contentId, MediaFile media) {
        this.contentType = contentType;
        this.contentId = contentId;
        this.media = media;
    }

    /** 三个标记都不成立时，这行关联就没有意义了 */
    public boolean isUnused() {
        return !cover && sortOrder == null && !inContent;
    }
}
