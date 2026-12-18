package com.heritage.museum.dto;

import com.heritage.museum.entity.User;
import com.heritage.museum.entity.Role;

/**
 * 对外返回的用户信息（不含密码哈希）。
 */
public record UserInfo(Long id, String username, String nickname, Role role, String roleLabel, boolean enabled) {

    public static UserInfo from(User u) {
        return new UserInfo(u.getId(), u.getUsername(), u.getNickname(), u.getRole(), u.getRole().getLabel(),
                u.isEnabled());
    }
}
