package com.heritage.museum.dto;

import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;

/** 批量生成时段时，每天的一个时间段。 */
public record SlotTimeRange(
        @NotNull(message = "请填写开始时间")
        LocalTime startTime,

        @NotNull(message = "请填写结束时间")
        LocalTime endTime) {
}
