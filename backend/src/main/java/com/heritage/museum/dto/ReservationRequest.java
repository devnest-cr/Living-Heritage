package com.heritage.museum.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 用户提交参观预约。 */
public record ReservationRequest(
        @NotNull(message = "请选择预约时段")
        Long slotId,

        @NotNull(message = "请填写参观人数")
        @Min(value = 1, message = "参观人数至少 1 人")
        @Max(value = 5, message = "每次最多预约 5 人")
        Integer visitors,

        @NotBlank(message = "请填写联系人姓名")
        @Size(max = 20, message = "联系人姓名最多 20 个字符")
        String contactName,

        @NotBlank(message = "请填写联系电话")
        @Pattern(regexp = "^1\\d{10}$", message = "请输入 11 位手机号")
        String contactPhone) {
}
