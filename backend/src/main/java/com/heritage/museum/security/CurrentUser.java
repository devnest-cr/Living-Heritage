package com.heritage.museum.security;

import com.heritage.museum.entity.Role;

/**
 * 从 JWT 中解析出的当前登录用户，放在 SecurityContext 的 principal 中。
 */
public record CurrentUser(Long id, String username, Role role) {

    public boolean is(Role r) {
        return role == r;
    }
}
