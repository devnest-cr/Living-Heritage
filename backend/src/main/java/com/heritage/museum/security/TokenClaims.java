package com.heritage.museum.security;

/**
 * 从 JWT 中解析出的原始声明。是否可用要结合数据库判断（账号是否启用、版本号是否一致），
 * 见 JwtAuthenticationFilter。
 */
public record TokenClaims(Long userId, int version) {
}
