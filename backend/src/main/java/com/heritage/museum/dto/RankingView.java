package com.heritage.museum.dto;

import com.heritage.museum.entity.ContentType;

/**
 * 浏览量排行中的一行。
 */
public record RankingView(ContentType type, String typeLabel, Long id, String name, long viewCount) {
}
