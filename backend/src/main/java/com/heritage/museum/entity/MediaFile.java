package com.heritage.museum.entity;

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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 媒体文件。同一内容（MD5 相同）只存一份，再次上传直接秒传。
 * 文件本体存放在 MinIO，这里只记录元数据。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "media_file",
        uniqueConstraints = @UniqueConstraint(name = "uk_media_md5", columnNames = "md5"),
        indexes = {
                @Index(name = "idx_media_kind_created", columnList = "kind, created_at"),
                @Index(name = "idx_media_ref_created", columnList = "ref_count, created_at"),
                @Index(name = "idx_media_uploader", columnList = "uploader_id")
        })
public class MediaFile extends BaseEntity {

    /** 文件内容的 MD5（32 位小写十六进制），合并时由服务端重新计算校验 */
    @Column(nullable = false, length = 32, updatable = false)
    private String md5;

    /** 首次上传时的文件名，仅用于媒体库展示 */
    @Column(nullable = false, length = 255)
    private String originalName;

    /** MinIO 对象路径，如 video/2026/12/&lt;md5&gt;.mp4 */
    @Column(nullable = false, length = 200, updatable = false)
    private String objectKey;

    /** 缩略图对象路径，只有图片才有；生成失败（如格式不受 ImageIO 支持）时为 null，前端回退到原图 */
    @Column(length = 200)
    private String thumbnailKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private MediaKind kind;

    @Column(nullable = false, length = 100)
    private String contentType;

    /** 字节数 */
    @Column(nullable = false, updatable = false)
    private long size;

    /** 图片宽高（像素），非图片为 null */
    private Integer width;

    private Integer height;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploader_id", nullable = false, updatable = false)
    private User uploader;

    /**
     * 引用数：有多少条内容在使用这个文件（item_media 的行数）。
     * 只通过 MediaFileRepository 的原子 UPDATE 加减；updatable = false 让实体保存时不写这一列，
     * 避免并发关联同一文件时互相覆盖。定时任务清理引用数为 0 且超过保留期的文件。
     */
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(name = "ref_count", nullable = false, updatable = false)
    private int refCount = 0;
}
