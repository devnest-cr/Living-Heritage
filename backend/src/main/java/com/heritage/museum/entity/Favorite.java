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
 * 用户收藏。用 (contentType, targetId) 指向展品/传承人/展览，
 * 唯一约束保证同一用户对同一内容只收藏一次。只能收藏已发布的内容；
 * 发布过的内容不能删除（只能下架），所以不会出现指向已删除内容的收藏。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "favorite",
        uniqueConstraints = @UniqueConstraint(name = "uk_favorite_user_target",
                columnNames = {"user_id", "content_type", "target_id"}),
        indexes = @Index(name = "idx_favorite_target", columnList = "content_type, target_id"))
public class Favorite extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false, length = 16, updatable = false)
    private ContentType contentType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private Long targetId;
}
