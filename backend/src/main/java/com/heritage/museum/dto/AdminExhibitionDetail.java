package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.Exhibition;
import com.heritage.museum.entity.User;

/** 后台展览详情（编辑页回显），含完整的展品编排（不论展品状态）。 */
public record AdminExhibitionDetail(Long id, String name, String subtitle, String summary, String content,
        LocalDate startDate, LocalDate endDate, List<ExhibitionItemView> items,
        ContentStatus status, String statusLabel, int version,
        Long creatorId, String creatorName, long viewCount,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime publishedAt) {

    public static AdminExhibitionDetail from(Exhibition e) {
        User u = e.getCreator();
        return new AdminExhibitionDetail(e.getId(), e.getName(), e.getSubtitle(), e.getSummary(), e.getContent(),
                e.getStartDate(), e.getEndDate(),
                e.getItems().stream().map(ExhibitionItemView::from).toList(),
                e.getStatus(), e.getStatus().getLabel(), e.getVersion(),
                u.getId(), u.getNickname(), e.getViewCount(),
                e.getCreatedAt(), e.getUpdatedAt(), e.getPublishedAt());
    }
}
