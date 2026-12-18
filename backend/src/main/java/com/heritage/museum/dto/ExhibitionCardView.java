package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.heritage.museum.entity.Exhibition;

/** 前台展览列表卡片（不含正文和展品）。 */
public record ExhibitionCardView(Long id, String name, String subtitle, String summary,
        LocalDate startDate, LocalDate endDate, long viewCount, LocalDateTime publishedAt) {

    public static ExhibitionCardView from(Exhibition e) {
        return new ExhibitionCardView(e.getId(), e.getName(), e.getSubtitle(), e.getSummary(),
                e.getStartDate(), e.getEndDate(), e.getViewCount(), e.getPublishedAt());
    }
}
