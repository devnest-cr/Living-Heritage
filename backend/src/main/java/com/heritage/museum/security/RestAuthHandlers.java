package com.heritage.museum.security;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 过滤器链中的认证/授权失败不会进入 @RestControllerAdvice，这里直接输出统一 JSON。
 */
public final class RestAuthHandlers {

    private RestAuthHandlers() {
    }

    public static AuthenticationEntryPoint entryPoint() {
        return (HttpServletRequest req, HttpServletResponse resp, AuthenticationException e) ->
                write(resp, 401, "未登录或登录已过期");
    }

    public static AccessDeniedHandler accessDeniedHandler() {
        return (HttpServletRequest req, HttpServletResponse resp, AccessDeniedException e) ->
                write(resp, 403, "无权访问该资源");
    }

    private static void write(HttpServletResponse resp, int code, String message) throws IOException {
        resp.setStatus(code);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"code\":" + code + ",\"message\":\"" + message + "\",\"data\":null}");
    }
}
