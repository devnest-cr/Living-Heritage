package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.Inheritor;

/** 前台传承人列表卡片（不含富文本生平）。 */
public record InheritorCardView(Long id, String name, HeritageLevel level, String levelLabel, String region,
        Integer birthYear, String summary, long viewCount, LocalDateTime publishedAt) {

    public static InheritorCardView from(Inheritor p) {
        HeritageLevel lv = p.getLevel();
        return new InheritorCardView(p.getId(), p.getName(), lv, lv == null ? null : lv.getLabel(), p.getRegion(),
                p.getBirthYear(), p.getSummary(), p.getViewCount(), p.getPublishedAt());
    }
}
