package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.Exhibition;
import com.heritage.museum.entity.ExhibitionItem;

/** 前台展览详情：正文 + 按顺序排列的展品（已下架的展品不展示）。 */
public record ExhibitionDetailView(Long id, String name, String subtitle, String summary, String content,
        LocalDate startDate, LocalDate endDate, List<ExhibitionStopView> items,
        long viewCount, LocalDateTime publishedAt) {

    public static ExhibitionDetailView from(Exhibition e) {
        List<ExhibitionStopView> stops = new ArrayList<>();
        int no = 1;
        for (ExhibitionItem ei : e.getItems()) {
            if (ei.getItem().getStatus() == ContentStatus.PUBLISHED) {
                stops.add(new ExhibitionStopView(no++, ei.getNote(), ItemCardView.from(ei.getItem())));
            }
        }
        return new ExhibitionDetailView(e.getId(), e.getName(), e.getSubtitle(), e.getSummary(), e.getContent(),
                e.getStartDate(), e.getEndDate(), stops, e.getViewCount(), e.getPublishedAt());
    }
}
