package com.heritage.museum.repository;

import com.heritage.museum.entity.User;
import com.heritage.museum.entity.Role;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    /** 统计可用的某角色账号数，用于防止禁用/降级最后一个管理员。 */
    long countByRoleAndEnabledTrue(Role role);
}
