// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

/**
 * <p>
 * 密码加密服务：基于 BCrypt 的单向哈希，不可逆。
 * 登录比对必须使用 {@link #matches(String, String)}，不能用密文再 encode 后等值比较。
 * 注意：encode 每次会生成不同的随机盐值，同一明文两次 encode 结果不同，属正常现象。
 * </p>
 *
 * @author sander 2026/10/13
 */
@Service
public class PasswordService {

    /** BCrypt 哈希强度（2^10 轮），开发期取 10 兼顾安全与性能 */
    private static final int STRENGTH = 10;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(STRENGTH, new SecureRandom());

    /**
     * 对明文密码进行 BCrypt 单向哈希（自动生成随机盐）
     *
     * @param rawPassword 明文密码
     * @return BCrypt 密文（含盐值与强度参数）
     */
    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /**
     * 校验明文密码与存储的 BCrypt 密文是否匹配（登录比对唯一正确方式）
     *
     * @param rawPassword     用户输入的明文密码
     * @param encodedPassword 数据库中存储的 BCrypt 密文
     * @return 匹配返回 true
     */
    public boolean matches(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        return encoder.matches(rawPassword, encodedPassword);
    }

    /**
     * 生成随机临时密码（8 位大小写字母 + 数字）
     */
    public String generateRandomPassword() {
        final String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}