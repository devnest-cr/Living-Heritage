package com.heritage.museum.dto;

import java.util.List;

/**
 * 已发布展品的分布：按分类、保护级别、地区（地区只取数量最多的若干个）。
 */
public record DistributionView(List<NamedCount> byCategory, List<NamedCount> byLevel, List<NamedCount> byRegion) {
}
