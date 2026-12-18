package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.entity.User;
import com.heritage.museum.entity.Role;
import com.heritage.museum.dto.CreateUserRequest;
import com.heritage.museum.dto.AdminUserView;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.common.PageResult;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.criteria.Predicate;

/**
 * 后台用户管理。只做软禁用，不物理删除（用户会关联评论、预约等数据）。
 * 禁用、改角色、重置密码都会递增 tokenVersion，使该用户已签发的 Token 立即失效。
 * 保护规则：不能禁用/降级自己，不能让系统失去最后一个可用管理员。
 */
@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);
    private static final int MAX_PAGE_SIZE = 100;
    /** 用 ! 而不是反斜杠作 LIKE 转义符，避免 MySQL 字符串字面量里的反斜杠歧义 */
    private static final char LIKE_ESCAPE = '!';

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** 分页查询，page 从 1 开始；keyword 模糊匹配用户名或昵称。 */
    @Transactional(readOnly = true)
    public PageResult<AdminUserView> list(String keyword, Role role, Boolean enabled, int page, int size) {
        int pageIndex = Math.max(page, 1) - 1;
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(pageIndex, pageSize, Sort.by(Sort.Direction.DESC, "id"));
        return PageResult.of(userRepository.findAll(filter(keyword, role, enabled), pageable), AdminUserView::from);
    }

    @Transactional(readOnly = true)
    public AdminUserView get(Long id) {
        return AdminUserView.from(load(id));
    }

    @Transactional
    public AdminUserView create(CreateUserRequest req) {
        String username = req.username();
        if (userRepository.existsByUsername(username)) {
            throw BusinessException.conflict("用户名已被占用");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setNickname(normalizeNickname(req.nickname(), username));
        user.setRole(req.role());
        // 并发创建同名用户时由唯一索引兜底，GlobalExceptionHandler 返回 409
        userRepository.saveAndFlush(user);
        log.info("管理员 {} 创建了用户 {}，角色 {}", operator().username(), username, req.role());
        return AdminUserView.from(user);
    }

    @Transactional
    public AdminUserView updateRole(Long id, Role role) {
        User target = load(id);
        if (target.getRole() == role) {
            return AdminUserView.from(target);
        }
        CurrentUser me = operator();
        if (target.getId().equals(me.id())) {
            throw BusinessException.badRequest("不能修改自己的角色");
        }
        if (target.getRole() == Role.ADMIN) {
            ensureAnotherActiveAdmin(target);
        }
        Role old = target.getRole();
        target.setRole(role);
        target.bumpTokenVersion();
        userRepository.saveAndFlush(target);
        log.info("管理员 {} 将用户 {} 的角色从 {} 改为 {}", me.username(), target.getUsername(), old, role);
        return AdminUserView.from(target);
    }

    @Transactional
    public AdminUserView updateStatus(Long id, boolean enabled) {
        User target = load(id);
        if (target.isEnabled() == enabled) {
            return AdminUserView.from(target);
        }
        CurrentUser me = operator();
        if (!enabled) {
            if (target.getId().equals(me.id())) {
                throw BusinessException.badRequest("不能禁用自己的账号");
            }
            if (target.getRole() == Role.ADMIN) {
                ensureAnotherActiveAdmin(target);
            }
            target.bumpTokenVersion();
        }
        target.setEnabled(enabled);
        userRepository.saveAndFlush(target);
        log.info("管理员 {} {}了用户 {}", me.username(), enabled ? "启用" : "禁用", target.getUsername());
        return AdminUserView.from(target);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        User target = load(id);
        CurrentUser me = operator();
        if (target.getId().equals(me.id())) {
            throw BusinessException.badRequest("修改自己的密码请使用“修改密码”功能");
        }
        target.setPassword(passwordEncoder.encode(newPassword));
        target.bumpTokenVersion();
        userRepository.saveAndFlush(target);
        log.info("管理员 {} 重置了用户 {} 的密码", me.username(), target.getUsername());
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(() -> BusinessException.notFound("用户不存在"));
    }

    private static CurrentUser operator() {
        return SecurityUtils.current();
    }

    /** target 是可用管理员时，确认除它之外还有其他可用管理员。 */
    private void ensureAnotherActiveAdmin(User target) {
        if (target.isEnabled() && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw BusinessException.conflict("至少需要保留一个可用的系统管理员");
        }
    }

    private static String normalizeNickname(String nickname, String username) {
        String n = nickname == null ? "" : nickname.strip();
        return n.isEmpty() ? username : n;
    }

    private static Specification<User> filter(String keyword, Role role, Boolean enabled) {
        String kw = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!kw.isEmpty()) {
                String pattern = "%" + escapeLike(kw) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("username")), pattern, LIKE_ESCAPE),
                        cb.like(cb.lower(root.<String>get("nickname")), pattern, LIKE_ESCAPE)));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (enabled != null) {
                predicates.add(cb.equal(root.get("enabled"), enabled));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** 关键字里的 % 和 _ 按普通字符匹配。 */
    private static String escapeLike(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (char c : s.toCharArray()) {
            if (c == LIKE_ESCAPE || c == '%' || c == '_') {
                sb.append(LIKE_ESCAPE);
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
