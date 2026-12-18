package com.heritage.museum.dto;

/**
 * 审核台逐字段对比的一行。before 为最近一次审核通过时的值（从未通过过则为 null），after 为当前值。
 */
public record FieldDiff(String label, String before, String after, boolean changed) {
}
