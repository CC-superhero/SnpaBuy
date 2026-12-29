package com.snapbuy.core.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class SensitiveDataCipher {
    private static final String PREFIX = "sb:v1:";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public SensitiveDataCipher(@Value("${snapbuy.data-key:}") String encodedKey) {
        if (encodedKey == null || encodedKey.isBlank())
            throw new IllegalStateException("请设置 SNAPBUY_DATA_KEY（Base64 编码的 32 字节密钥）");
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("SNAPBUY_DATA_KEY 不是有效的 Base64 密钥", ex);
        }
        if (raw.length != 32) throw new IllegalStateException("SNAPBUY_DATA_KEY 必须是 32 字节密钥");
        key = new SecretKeySpec(raw, "AES");
    }

    public boolean isEncrypted(String value) { return value != null && value.startsWith(PREFIX); }

    public String encrypt(String plaintext) {
        if (plaintext == null) return null;
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(encryptBytes(plaintext.getBytes(StandardCharsets.UTF_8)));
    }

    public byte[] encryptBytes(byte[] plaintext) {
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] encrypted = cipher.doFinal(plaintext);
            byte[] payload = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, payload, 0, nonce.length);
            System.arraycopy(encrypted, 0, payload, nonce.length, encrypted.length);
            return payload;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("敏感资料加密失败", ex);
        }
    }

    public String decrypt(String stored) {
        if (stored == null) return null;
        if (!isEncrypted(stored)) throw new IllegalStateException("发现未加密的敏感资料，请先执行资料迁移");
        try {
            return new String(decryptBytes(Base64.getUrlDecoder().decode(stored.substring(PREFIX.length()))), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("无法解密敏感资料：密文格式错误", ex);
        }
    }

    public byte[] decryptBytes(byte[] payload) {
        try {
            if (payload.length < NONCE_BYTES + TAG_BITS / 8) throw new IllegalArgumentException("密文长度不足");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, payload, 0, NONCE_BYTES));
            return cipher.doFinal(payload, NONCE_BYTES, payload.length - NONCE_BYTES);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("无法解密敏感资料：请检查 SNAPBUY_DATA_KEY 是否与加密时一致", ex);
        }
    }
}
