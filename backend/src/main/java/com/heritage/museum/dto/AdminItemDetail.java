package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.Category;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.User;

/** 后台展品详情（编辑页回显）。 */
public record AdminItemDetail(Long id, String name, Long categoryId, String categoryName,
        HeritageLevel level, String levelLabel, String region, String summary, String content,
        ContentStatus status, String statusLabel, int version,
        Long creatorId, String creatorName, long viewCount,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime publishedAt) {

    public static AdminItemDetail from(HeritageItem i) {
        Category c = i.getCategory();
        HeritageLevel lv = i.getLevel();
        User u = i.getCreator();
        return new AdminItemDetail(i.getId(), i.getName(),
                c == null ? null : c.getId(), c == null ? null : c.getName(),
                lv, lv == null ? null : lv.getLabel(), i.getRegion(), i.getSummary(), i.getContent(),
                i.getStatus(), i.getStatus().getLabel(), i.getVersion(),
                u.getId(), u.getNickname(), i.getViewCount(),
                i.getCreatedAt(), i.getUpdatedAt(), i.getPublishedAt());
    }
}
