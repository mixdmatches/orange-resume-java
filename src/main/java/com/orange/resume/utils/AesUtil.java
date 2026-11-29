package com.orange.resume.utils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;

public final class AesUtil {

    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 16;
    private static final int TAG_BITS = 128;

    private AesUtil() {
    }

    /**
     * 加密明文，返回二进制密文
     */
    public static byte[] encrypt(String plaintext, String hexKey) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(hexKey), new GCMParameterSpec(TAG_BITS, iv));
            byte[] output = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            // Java doFinal 返回 ciphertext‖tag，拆出 tag 后按 iv‖tag‖ciphertext 拼接
            byte[] ciphertext = Arrays.copyOfRange(output, 0, output.length - TAG_LENGTH);
            byte[] tag = Arrays.copyOfRange(output, output.length - TAG_LENGTH, output.length);
            return pack(iv, tag, ciphertext);
        } catch (Exception e) {
            throw new IllegalStateException("AES 加密失败", e);
        }
    }

    /**
     * 解密二进制密文，返回明文字符串
     */
    public static String decrypt(byte[] packed, String hexKey) {
        try {
            if (packed == null || packed.length <= IV_LENGTH + TAG_LENGTH) {
                throw new IllegalArgumentException("密文长度不足");
            }
            byte[] iv = Arrays.copyOfRange(packed, 0, IV_LENGTH);
            byte[] tag = Arrays.copyOfRange(packed, IV_LENGTH, IV_LENGTH + TAG_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(packed, IV_LENGTH + TAG_LENGTH, packed.length);
            // Java 解密需把 tag 附加到密文末尾
            byte[] withTag = new byte[ciphertext.length + TAG_LENGTH];
            System.arraycopy(ciphertext, 0, withTag, 0, ciphertext.length);
            System.arraycopy(tag, 0, withTag, ciphertext.length, TAG_LENGTH);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey(hexKey), new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(withTag), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalArgumentException("AES 解密失败", e);
        }
    }

    /**
     * 64 位 hex 密钥解码为 SecretKeySpec
     */
    private static SecretKeySpec secretKey(String hexKey) {
        byte[] key = HexFormat.of().parseHex(hexKey);
        return new SecretKeySpec(key, "AES");
    }

    /**
     * 按 iv‖tag‖ciphertext 顺序拼接三段
     */
    private static byte[] pack(byte[] iv, byte[] tag, byte[] ciphertext) {
        byte[] result = new byte[iv.length + tag.length + ciphertext.length];
        System.arraycopy(iv, 0, result, 0, iv.length);
        System.arraycopy(tag, 0, result, iv.length, tag.length);
        System.arraycopy(ciphertext, 0, result, iv.length + tag.length, ciphertext.length);
        return result;
    }
}
