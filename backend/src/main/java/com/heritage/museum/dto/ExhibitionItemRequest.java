package com.heritage.museum.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 展览中的一个展品，在列表中的位置就是展出顺序。 */
public record ExhibitionItemRequest(
        @NotNull(message = "请选择展品")
        Long itemId,

        @Size(max = 500, message = "展品解说最多 500 个字符")
        String note) {
}
