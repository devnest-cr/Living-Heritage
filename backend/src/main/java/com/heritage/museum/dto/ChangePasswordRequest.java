package com.heritage.museum.dto;

import com.heritage.museum.common.PasswordRules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "请输入原密码") @Size(max = 64, message = "原密码错误") String oldPassword,

        @NotBlank(message = "请输入新密码")
        @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE)
        String newPassword) {
}
