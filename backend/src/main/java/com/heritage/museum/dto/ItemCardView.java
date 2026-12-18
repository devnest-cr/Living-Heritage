package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.Category;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.HeritageLevel;

/** 前台展品列表卡片（不含富文本详情）。 */
public record ItemCardView(Long id, String name, Long categoryId, String categoryName,
        HeritageLevel level, String levelLabel, String region, String summary,
        long viewCount, LocalDateTime publishedAt) {

    public static ItemCardView from(HeritageItem i) {
        Category c = i.getCategory();
        HeritageLevel lv = i.getLevel();
        return new ItemCardView(i.getId(), i.getName(),
                c == null ? null : c.getId(), c == null ? null : c.getName(),
                lv, lv == null ? null : lv.getLabel(), i.getRegion(), i.getSummary(),
                i.getViewCount(), i.getPublishedAt());
    }
}
