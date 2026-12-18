package com.heritage.museum.dto;

/** 当前用户是否已收藏，以及该内容的总收藏数。 */
public record FavoriteStatusView(boolean favorited, long count) {
}
