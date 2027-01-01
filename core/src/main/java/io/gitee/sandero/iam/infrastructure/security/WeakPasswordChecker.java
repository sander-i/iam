// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.security;

import java.util.Locale;
import java.util.Set;

/**
 * 弱口令库校验（§11）：拒绝常见弱口令。生产建议接入外部弱口令库/词典。
 */
public final class WeakPasswordChecker {

    private static final Set<String> WEAK = Set.of(
            "123456", "12345678", "123456789", "1234567890", "123123", "111111", "000000",
            "666666", "888888", "password", "password1", "admin123", "admin", "root",
            "qwerty", "qwerty123", "abc123", "iloveyou", "1qaz2wsx", "123qwe", "11111111",
            "88888888", "00000000", "p@ssw0rd", "passw0rd", "welcome", "letmein"
    );

    private WeakPasswordChecker() {
    }

    public static boolean isWeak(String password) {
        if (password == null || password.isEmpty()) {
            return true;
        }
        return WEAK.contains(password.toLowerCase(Locale.ROOT));
    }
}
