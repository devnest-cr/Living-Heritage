package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 新建/修改单个预约时段。enabled 为空时按开放处理。 */
public record SlotRequest(
        @NotNull(message = "请选择日期")
        LocalDate visitDate,

        @NotNull(message = "请填写开始时间")
        LocalTime startTime,

        @NotNull(message = "请填写结束时间")
        LocalTime endTime,

        @NotNull(message = "请填写名额")
        @Min(value = 1, message = "名额至少为 1")
        @Max(value = 1000, message = "名额最多为 1000")
        Integer capacity,

        Boolean enabled,

        @Size(max = 100, message = "备注最多 100 个字符")
        String note) {
}
