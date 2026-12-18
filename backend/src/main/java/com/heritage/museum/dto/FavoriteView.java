package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.Favorite;

/** 我的收藏。available 为 false 表示内容已下架，前端置灰、不可点击。 */
public record FavoriteView(Long id, ContentType type, String typeLabel, Long targetId, String name,
        boolean available, LocalDateTime createdAt) {

    public static FavoriteView from(Favorite f, AuditableContent c) {
        boolean available = c != null && c.getStatus() == ContentStatus.PUBLISHED;
        return new FavoriteView(f.getId(), f.getContentType(), f.getContentType().getLabel(), f.getTargetId(),
                c == null ? "（内容已删除）" : c.getName(), available, f.getCreatedAt());
    }
}
