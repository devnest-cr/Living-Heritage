package com.heritage.museum.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.Inheritor;
import com.heritage.museum.entity.User;

/** 后台传承人详情（编辑页回显），含全部关联展品（不论状态）。 */
public record AdminInheritorDetail(Long id, String name, HeritageLevel level, String levelLabel, String region,
        Integer birthYear, String summary, String content, List<RelatedItemView> items,
        ContentStatus status, String statusLabel, int version,
        Long creatorId, String creatorName, long viewCount,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime publishedAt) {

    public static AdminInheritorDetail from(Inheritor p) {
        HeritageLevel lv = p.getLevel();
        User u = p.getCreator();
        return new AdminInheritorDetail(p.getId(), p.getName(), lv, lv == null ? null : lv.getLabel(), p.getRegion(),
                p.getBirthYear(), p.getSummary(), p.getContent(),
                p.getItems().stream().map(RelatedItemView::from).toList(),
                p.getStatus(), p.getStatus().getLabel(), p.getVersion(),
                u.getId(), u.getNickname(), p.getViewCount(),
                p.getCreatedAt(), p.getUpdatedAt(), p.getPublishedAt());
    }
}
