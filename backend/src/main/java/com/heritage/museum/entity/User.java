package com.heritage.museum.entity;

import org.hibernate.annotations.ColumnDefault;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sys_user")
public class User extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String username;

    /** BCrypt 哈希，不存明文 */
    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 32)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    /** 禁用后无法登录 */
    @Column(nullable = false)
    private boolean enabled = true;

    /**
     * Token 版本号，写入 JWT 的 ver 声明。禁用、改角色、重置或修改密码时递增，
     * 旧 Token 因版本不一致立即失效。列默认值 0，便于 ddl-auto 给已有数据补列。
     */
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(nullable = false)
    private int tokenVersion = 0;

    public void bumpTokenVersion() {
        this.tokenVersion++;
    }
}
