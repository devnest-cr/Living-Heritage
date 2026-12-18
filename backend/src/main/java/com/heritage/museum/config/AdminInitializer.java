package com.heritage.museum.config;

import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.entity.User;
import com.heritage.museum.entity.Role;

import java.security.SecureRandom;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 首次启动时若没有任何管理员，创建初始管理员账号。
 * 密码取 APP_ADMIN_INITIAL_PWD；未配置则随机生成，只在日志中打印这一次。
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String initialPwd;

    public AdminInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${app.admin.username:admin}") String username,
            @Value("${app.admin.initial-pwd:}") String initialPwd) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.initialPwd = initialPwd;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            log.debug("已存在管理员账号，跳过创建初始管理员");
            return;
        }
        if (userRepository.existsByUsername(username)) {
            log.warn("用户名 {} 已被非管理员账号占用，跳过创建初始管理员", username);
            return;
        }
        boolean generated = initialPwd == null || initialPwd.isBlank();
        String raw = generated ? randomPassword() : initialPwd;

        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(raw));
        admin.setNickname("系统管理员");
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);

        if (generated) {
            log.warn("已创建初始管理员 {}，随机密码：{} （只显示这一次，请登录后修改；也可通过 APP_ADMIN_INITIAL_PWD 指定）",
                    username, raw);
        } else {
            log.info("已创建初始管理员 {}，密码取自 APP_ADMIN_INITIAL_PWD", username);
        }
    }

    /** 12 字节随机数 → 16 位 URL 安全 Base64，后缀 "a1" 保证满足字母+数字规则。 */
    private static String randomPassword() {
        byte[] bytes = new byte[12];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + "a1";
    }
}
