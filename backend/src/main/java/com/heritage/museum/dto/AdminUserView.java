package com.heritage.museum.dto;

import com.heritage.museum.entity.User;
import com.heritage.museum.entity.Role;

import java.time.LocalDateTime;

/**
 * 后台用户列表/详情返回的用户信息（不含密码哈希和 tokenVersion）。
 */
public record AdminUserView(Long id, String username, String nickname, Role role, String roleLabel,
        boolean enabled, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static AdminUserView from(User u) {
        return new AdminUserView(u.getId(), u.getUsername(), u.getNickname(), u.getRole(),
                u.getRole().getLabel(), u.isEnabled(), u.getCreatedAt(), u.getUpdatedAt());
    }
}
