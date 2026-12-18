package com.heritage.museum.dto;

import com.heritage.museum.entity.ContentType;

import jakarta.validation.constraints.NotNull;

/** 收藏：{ "type": "ITEM", "targetId": 1 } */
public record FavoriteRequest(
        @NotNull(message = "请指定内容类型")
        ContentType type,

        @NotNull(message = "请指定内容")
        Long targetId) {
}
