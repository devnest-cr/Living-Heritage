package com.heritage.museum.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.heritage.museum.entity.User;
import com.heritage.museum.repository.UserRepository;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 从 Authorization: Bearer <token> 中解析用户并写入 SecurityContext。
 * 签名有效后再按 userId 查库：账号被禁用或 tokenVersion 不一致（被改角色、重置密码等）时视为未登录；
 * 角色以数据库为准，管理员调整后立即生效。
 * Token 无效时不抛异常，交给后续授权规则 + EntryPoint 返回 401；公开接口仍可匿名访问。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            try {
                TokenClaims claims = jwtService.parse(header.substring(PREFIX.length()));
                userRepository.findById(claims.userId())
                        .filter(User::isEnabled)
                        .filter(u -> u.getTokenVersion() == claims.version())
                        .ifPresentOrElse(this::authenticate, SecurityContextHolder::clearContext);
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(User user) {
        CurrentUser principal = new CurrentUser(user.getId(), user.getUsername(), user.getRole());
        var auth = new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
