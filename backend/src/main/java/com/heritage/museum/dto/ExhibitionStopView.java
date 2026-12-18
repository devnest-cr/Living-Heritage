package com.heritage.museum.dto;

/** 前台展览中的一站：no 为展出序号（从 1 开始，只计已发布的展品），note 为本展览中的解说。 */
public record ExhibitionStopView(int no, String note, ItemCardView item) {
}
