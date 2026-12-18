package com.heritage.museum.dto;

/** 批量生成结果：created 为新建的时段数，skipped 为因重叠或已过时间而跳过的数量。 */
public record SlotBatchResult(int created, int skipped) {
}
