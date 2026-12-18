package com.heritage.museum.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "请输入用户名") @Size(max = 32, message = "用户名或密码错误") String username,
        @NotBlank(message = "请输入密码") @Size(max = 64, message = "用户名或密码错误") String password) {
}
