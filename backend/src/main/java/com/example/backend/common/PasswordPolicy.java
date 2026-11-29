package com.example.backend.common;

import java.util.regex.Pattern;

/**
 * 密码复杂度策略：8–32 位可见 ASCII，且同时包含字母和数字。
 * 注册、修改密码、密码重置统一使用该规则。
 */
public final class PasswordPolicy {

    private static final Pattern PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,32}$");

    private static final String MESSAGE = "密码需 8–32 位，且同时包含字母和数字";

    private PasswordPolicy() {
    }

    public static boolean isValid(String password) {
        return password != null && PATTERN.matcher(password).matches();
    }

    public static void requireValid(String password) {
        if (!isValid(password)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, MESSAGE);
        }
    }
}
