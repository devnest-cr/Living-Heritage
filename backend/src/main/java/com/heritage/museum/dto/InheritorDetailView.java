package com.heritage.museum.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.Inheritor;

/** 前台传承人详情，items 只包含已发布的关联展品。 */
public record InheritorDetailView(Long id, String name, HeritageLevel level, String levelLabel, String region,
        Integer birthYear, String summary, String content, List<ItemCardView> items,
        long viewCount, LocalDateTime publishedAt) {

    public static InheritorDetailView from(Inheritor p) {
        HeritageLevel lv = p.getLevel();
        List<ItemCardView> items = p.getItems().stream()
                .filter(i -> i.getStatus() == ContentStatus.PUBLISHED)
                .map(ItemCardView::from)
                .toList();
        return new InheritorDetailView(p.getId(), p.getName(), lv, lv == null ? null : lv.getLabel(), p.getRegion(),
                p.getBirthYear(), p.getSummary(), p.getContent(), items, p.getViewCount(), p.getPublishedAt());
    }
}
