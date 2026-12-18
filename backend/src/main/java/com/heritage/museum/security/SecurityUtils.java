package com.heritage.museum.security;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.heritage.museum.exception.BusinessException;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** 当前登录用户；未登录时抛出 401。 */
    public static CurrentUser current() {
        return currentOptional().orElseThrow(() -> BusinessException.unauthorized("未登录或登录已过期"));
    }

    /** 公开接口中可选地获取登录用户（如详情页判断是否已收藏）。 */
    public static Optional<CurrentUser> currentOptional() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CurrentUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }
}
