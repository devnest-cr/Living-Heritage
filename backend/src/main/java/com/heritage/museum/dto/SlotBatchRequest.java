package com.heritage.museum.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 批量生成预约时段：在 [fromDate, toDate] 的每一天（跳过 closedDays，如闭馆的 MONDAY）
 * 按 times 生成时段；和已有时段重叠的跳过。
 */
public record SlotBatchRequest(
        @NotNull(message = "请选择开始日期")
        LocalDate fromDate,

        @NotNull(message = "请选择结束日期")
        LocalDate toDate,

        @NotEmpty(message = "请至少填写一个时间段")
        @Size(max = 10, message = "每天最多 10 个时间段")
        List<@Valid @NotNull(message = "时间段不能为空") SlotTimeRange> times,

        @NotNull(message = "请填写名额")
        @Min(value = 1, message = "名额至少为 1")
        @Max(value = 1000, message = "名额最多为 1000")
        Integer capacity,

        List<DayOfWeek> closedDays,

        @Size(max = 100, message = "备注最多 100 个字符")
        String note) {
}
