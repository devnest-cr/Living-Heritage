package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.Inheritor;
import com.heritage.museum.entity.User;

/** 后台传承人列表（不含富文本生平）。version 供前端修改时回传。 */
public record AdminInheritorView(Long id, String name, HeritageLevel level, String levelLabel, String region,
        Integer birthYear, String summary, ContentStatus status, String statusLabel, int version,
        Long creatorId, String creatorName, long viewCount,
        LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime publishedAt) {

    public static AdminInheritorView from(Inheritor p) {
        HeritageLevel lv = p.getLevel();
        User u = p.getCreator();
        return new AdminInheritorView(p.getId(), p.getName(), lv, lv == null ? null : lv.getLabel(), p.getRegion(),
                p.getBirthYear(), p.getSummary(), p.getStatus(), p.getStatus().getLabel(), p.getVersion(),
                u.getId(), u.getNickname(), p.getViewCount(),
                p.getCreatedAt(), p.getUpdatedAt(), p.getPublishedAt());
    }
}
