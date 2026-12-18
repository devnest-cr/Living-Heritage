package com.heritage.museum.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 入馆核销：输入或扫码得到的预约码，不区分大小写，可带空格或连字符。 */
public record VerifyRequest(
        @NotBlank(message = "请输入预约码")
        @Size(max = 16, message = "预约码不正确")
        String code) {
}
