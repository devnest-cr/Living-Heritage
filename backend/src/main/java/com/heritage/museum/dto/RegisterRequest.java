package com.heritage.museum.dto;

import com.heritage.museum.common.PasswordRules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "请输入用户名")
        @Pattern(regexp = "^[A-Za-z0-9_]{4,32}$", message = "用户名为 4-32 位字母、数字或下划线")
        String username,

        @NotBlank(message = "请输入密码")
        @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE)
        String password,

        @Size(max = 32, message = "昵称最多 32 个字符")
        String nickname) {
}
