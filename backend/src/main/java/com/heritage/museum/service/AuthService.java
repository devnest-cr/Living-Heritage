package com.heritage.museum.service;

import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.dto.LoginRequest;
import com.heritage.museum.dto.LoginResponse;
import com.heritage.museum.dto.RegisterRequest;
import com.heritage.museum.dto.ChangePasswordRequest;
import com.heritage.museum.common.PasswordRules;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.security.JwtService;
import com.heritage.museum.security.SecurityUtils;
import com.heritage.museum.entity.Role;
import com.heritage.museum.entity.User;
import com.heritage.museum.dto.UserInfo;
import com.heritage.museum.repository.UserRepository;

@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "用户名或密码错误";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /** 用户不存在时也做一次哈希比对，避免通过响应时间判断用户名是否存在。 */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing-0");
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest req) {
        String raw = req.password();
        if (PasswordRules.exceedsBcryptLimit(raw)) {
            throw BusinessException.unauthorized(BAD_CREDENTIALS);
        }
        Optional<User> found = userRepository.findByUsername(req.username().strip());
        boolean matches = passwordEncoder.matches(raw, found.map(User::getPassword).orElse(dummyHash));
        User user = found.filter(u -> matches)
                .orElseThrow(() -> BusinessException.unauthorized(BAD_CREDENTIALS));
        // 只有密码正确时才提示禁用，不会泄露账号是否存在
        if (!user.isEnabled()) {
            throw BusinessException.forbidden("账号已被禁用，请联系管理员");
        }
        return issue(user);
    }

    /** 公开注册只能得到 USER 角色；编辑、审核员由管理员在后台分配。 */
    @Transactional
    public LoginResponse register(RegisterRequest req) {
        String username = req.username();
        if (userRepository.existsByUsername(username)) {
            throw BusinessException.conflict("用户名已被占用");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(req.password()));
        String nickname = req.nickname() == null ? "" : req.nickname().strip();
        user.setNickname(nickname.isEmpty() ? username : nickname);
        user.setRole(Role.USER);
        // 并发注册同名用户时由唯一索引兜底，GlobalExceptionHandler 返回 409
        userRepository.saveAndFlush(user);
        return issue(user);
    }

    @Transactional(readOnly = true)
    public UserInfo me() {
        return UserInfo.from(loadActiveCurrentUser());
    }

    /** 改密后递增 tokenVersion，其他设备上的旧 Token 全部失效；返回新 Token 让当前客户端保持登录。 */
    @Transactional
    public LoginResponse changePassword(ChangePasswordRequest req) {
        User user = loadActiveCurrentUser();
        if (PasswordRules.exceedsBcryptLimit(req.oldPassword())
                || !passwordEncoder.matches(req.oldPassword(), user.getPassword())) {
            throw BusinessException.badRequest("原密码错误");
        }
        if (req.oldPassword().equals(req.newPassword())) {
            throw BusinessException.badRequest("新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        user.bumpTokenVersion();
        return issue(user);
    }

    /**
     * JWT 是无状态的，账号被禁用或删除后旧 Token 仍能通过签名校验，
     * 因此涉及账号本身的操作再查一次库确认。
     */
    private User loadActiveCurrentUser() {
        Long id = SecurityUtils.current().id();
        return userRepository.findById(id)
                .filter(User::isEnabled)
                .orElseThrow(() -> BusinessException.unauthorized("账号不存在或已被禁用，请重新登录"));
    }

    private LoginResponse issue(User user) {
        return new LoginResponse(jwtService.generate(user), jwtService.getExpirationMinutes() * 60,
                UserInfo.from(user));
    }
}
