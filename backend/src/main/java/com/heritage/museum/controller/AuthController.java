package com.heritage.museum.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.service.AuthService;
import com.heritage.museum.dto.LoginRequest;
import com.heritage.museum.dto.LoginResponse;
import com.heritage.museum.dto.RegisterRequest;
import com.heritage.museum.dto.ChangePasswordRequest;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.UserInfo;

import jakarta.validation.Valid;

/**
 * 认证接口。退出登录由前端丢弃 Token 完成（JWT 无状态，服务端不保存会话）。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    @GetMapping("/me")
    public Result<UserInfo> me() {
        return Result.ok(authService.me());
    }

    /** 修改成功后该账号所有旧 Token 失效，这里返回新 Token，前端直接替换即可。 */
    @PutMapping("/password")
    public Result<LoginResponse> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        return Result.ok(authService.changePassword(req));
    }
}
