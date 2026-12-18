package com.heritage.museum.dto;

import java.util.List;

import com.heritage.museum.entity.ContentType;

/**
 * 某类内容按状态的数量。byStatus 按 ContentStatus 定义顺序列出全部状态，没有数据的为 0。
 */
public record ContentStatsView(ContentType type, String typeLabel, long total, List<NamedCount> byStatus) {
}
