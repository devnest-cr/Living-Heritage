package com.heritage.museum.dto;

/**
 * 统计里通用的“键 + 显示名 + 数量”。key 是枚举名或 ID，供前端筛选/配色；label 直接展示。
 */
public record NamedCount(String key, String label, long count) {
}
