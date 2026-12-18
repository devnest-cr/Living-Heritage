package com.heritage.museum.dto;

import com.heritage.museum.entity.Role;
import com.heritage.museum.common.PasswordRules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 管理员直接创建账号（如内容编辑、审核员），规则与公开注册一致，但可指定角色。 */
public record CreateUserRequest(
        @NotBlank(message = "请输入用户名")
        @Pattern(regexp = "^[A-Za-z0-9_]{4,32}$", message = "用户名为 4-32 位字母、数字或下划线")
        String username,

        @NotBlank(message = "请输入密码")
        @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE)
        String password,

        @Size(max = 32, message = "昵称最多 32 个字符")
        String nickname,

        @NotNull(message = "请选择角色")
        Role role) {
}
