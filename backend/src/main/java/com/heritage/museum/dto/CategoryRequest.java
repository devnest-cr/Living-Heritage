package com.heritage.museum.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 新建/修改分类。sortOrder 不填时为 0。 */
public record CategoryRequest(
        @NotBlank(message = "请输入分类名称")
        @Size(max = 32, message = "分类名称最多 32 个字符")
        String name,

        @Size(max = 200, message = "分类说明最多 200 个字符")
        String description,

        @Min(value = 0, message = "排序值不能小于 0")
        @Max(value = 9999, message = "排序值不能大于 9999")
        Integer sortOrder) {
}
