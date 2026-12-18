package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.Exhibition;
import com.heritage.museum.entity.User;

/** 后台展览列表（不含正文和展品编排）。version 供前端修改时回传。 */
public record AdminExhibitionView(Long id, String name, String subtitle, String summary,
        LocalDate startDate, LocalDate endDate,
        ContentStatus status, String statusLabel, int version,
        Long creatorId, String creatorName, long viewCount,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime publishedAt) {

    public static AdminExhibitionView from(Exhibition e) {
        User u = e.getCreator();
        return new AdminExhibitionView(e.getId(), e.getName(), e.getSubtitle(), e.getSummary(),
                e.getStartDate(), e.getEndDate(),
                e.getStatus(), e.getStatus().getLabel(), e.getVersion(),
                u.getId(), u.getNickname(), e.getViewCount(),
                e.getCreatedAt(), e.getUpdatedAt(), e.getPublishedAt());
    }
}
