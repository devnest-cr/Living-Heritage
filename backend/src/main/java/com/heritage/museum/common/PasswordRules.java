package com.heritage.museum.common;

import java.nio.charset.StandardCharsets;

/**
 * 密码规则：8-64 位可见 ASCII 字符，至少包含一个字母和一个数字。
 * 限制为 ASCII 是因为 BCrypt 只处理前 72 字节，中文等多字节字符很容易超长。
 */
public final class PasswordRules {

    public static final String REGEX = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$";
    public static final String MESSAGE = "密码需 8-64 位，至少包含字母和数字，不能含空格或中文";

    /** BCrypt 的输入上限 */
    private static final int BCRYPT_MAX_BYTES = 72;

    private PasswordRules() {
    }

    /** 超过 BCrypt 上限的输入不参与比对（新版 Spring Security 会直接抛异常）。 */
    public static boolean exceedsBcryptLimit(String raw) {
        return raw.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
    }
}
