package com.heritage.museum.dto;

/**
 * 前台公开数字：只统计已发布的内容。totalViews 为三类已发布内容浏览量之和。
 */
public record PublicOverviewView(long items, long inheritors, long exhibitions, long totalViews) {
}
