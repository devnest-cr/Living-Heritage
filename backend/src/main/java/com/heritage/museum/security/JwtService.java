package com.heritage.museum.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import com.heritage.museum.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/**
 * JWT 签发与解析（HS256）。Token 中携带 userId / username / role / ver。
 * ver 对应 User.tokenVersion：禁用、改角色、重置或修改密码时递增，
 * JwtAuthenticationFilter 每次请求查库比对，版本不一致的旧 Token 立即失效。
 * 密钥来自环境变量 APP_JWT_SECRET；未配置时生成临时随机密钥（仅适合开发环境）。
 */
@Component
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final long expirationMinutes;

    public JwtService(Environment env) {
        String configured = env.getProperty("app.jwt.secret");
        if (configured == null || configured.isBlank()) {
            this.key = Jwts.SIG.HS256.key().build();
            log.warn("未配置 APP_JWT_SECRET，已生成临时 JWT 密钥，重启后已签发的 Token 将失效");
        } else {
            this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(configured));
        }
        this.expirationMinutes = env.getProperty("app.jwt.expiration-minutes", Long.class, 1440L);
    }

    public String generate(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("role", user.getRole().name())
                .claim("ver", user.getTokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    public long getExpirationMinutes() {
        return expirationMinutes;
    }

    /**
     * 校验签名与过期时间，失败时抛出 JwtException；缺少必要声明时抛出 IllegalArgumentException。
     * role 不从 Token 读取，以数据库为准。
     */
    public TokenClaims parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        Integer ver = claims.get("ver", Integer.class);
        if (claims.getSubject() == null || ver == null) {
            throw new IllegalArgumentException("token missing required claims");
        }
        return new TokenClaims(Long.valueOf(claims.getSubject()), ver);
    }
}
