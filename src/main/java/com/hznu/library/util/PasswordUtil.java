package com.hznu.library.util;

import com.hznu.library.exception.BizException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * 密码工具：SHA-256 加盐哈希。
 * 库里只存 salt 与 hash，任何地方都不出现明文。
 */
public final class PasswordUtil {

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** 生成 16 位十六进制随机盐 */
    public static String randomSalt() {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** 计算 SHA-256(salt + 明文) 的十六进制串（64 字符） */
    public static String hash(String rawPassword, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((salt + rawPassword).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new BizException("当前 JDK 不支持 SHA-256", e);
        }
    }

    /** 校验明文是否与库中的哈希一致 */
    public static boolean verify(String rawPassword, String salt, String expectedHash) {
        if (rawPassword == null || salt == null || expectedHash == null) {
            return false;
        }
        return hash(rawPassword, salt).equalsIgnoreCase(expectedHash);
    }
}
