package sunghs.java.utils.cipher;

import sunghs.java.utils.exception.DecryptionException;
import sunghs.java.utils.exception.EncryptionException;
import sunghs.java.utils.exception.InvalidCipherKeyException;
import sunghs.java.utils.exception.JavaUtilsException;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.ProviderException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 기존 CBC와 인증 암호화 방식인 GCM을 제공하는 AES-128입니다.<br>
 * AES-128 with legacy CBC and authenticated GCM operations.
 */
public class Aes128 {

    private static final String CBC = "AES/CBC/PKCS5Padding";
    private static final String GCM = "AES/GCM/NoPadding";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec secretKey;
    private final IvParameterSpec legacyIv;

    public Aes128(final String key) {
        if (key == null || key.isBlank()) {
            throw InvalidCipherKeyException.aes128();
        }
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length != 16) {
            throw InvalidCipherKeyException.aes128();
        }
        secretKey = new SecretKeySpec(keyBytes, "AES");
        legacyIv = new IvParameterSpec(keyBytes);
    }

    /**
     * 호환성을 위해 기존 CBC 형식으로 암호화합니다.<br>
     * Encrypts using the original CBC format for interoperability.
     */
    public String encrypt(final String str) {
        byte[] plaintext = JavaUtilsException.requireNonNull(str, "str").getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder()
            .encodeToString(processCbc(Cipher.ENCRYPT_MODE, plaintext));
    }

    public String decrypt(final String str) {
        byte[] ciphertext = decode(str, "AES-CBC");
        return new String(processCbc(Cipher.DECRYPT_MODE, ciphertext), StandardCharsets.UTF_8);
    }

    /**
     * 무작위 12바이트 논스, 암호문, 16바이트 인증 태그를 순서대로 연결해 Base64로 반환합니다.<br>
     * Returns Base64 of a random 12-byte nonce followed by the ciphertext and 16-byte tag.
     */
    public String encryptGcm(final String str) {
        byte[] plaintext = JavaUtilsException.requireNonNull(str, "str").getBytes(StandardCharsets.UTF_8);
        byte[] nonce = new byte[NONCE_BYTES];

        try {
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance(GCM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(plaintext);
            byte[] payload = ByteBuffer.allocate(nonce.length + ciphertext.length)
                .put(nonce)
                .put(ciphertext)
                .array();
            return Base64.getEncoder()
                .encodeToString(payload);
        } catch (GeneralSecurityException | ProviderException e) {
            throw new EncryptionException(e, "AES-GCM");
        }
    }

    public String decryptGcm(final String str) {
        byte[] payload = decode(str, "AES-GCM");

        if (payload.length < NONCE_BYTES + TAG_BITS / Byte.SIZE) {
            throw DecryptionException.invalidGcmLength();
        }

        try {
            Cipher cipher = Cipher.getInstance(GCM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_BITS, payload, 0, NONCE_BYTES));
            return new String(cipher.doFinal(payload, NONCE_BYTES, payload.length - NONCE_BYTES),
                StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | ProviderException e) {
            throw DecryptionException.failed(e, "AES-GCM");
        }
    }

    private byte[] processCbc(int mode, byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance(CBC);
            cipher.init(mode, secretKey, legacyIv);
            return cipher.doFinal(data);
        } catch (GeneralSecurityException | ProviderException e) {
            if (mode == Cipher.ENCRYPT_MODE) {
                throw new EncryptionException(e, "AES-CBC");
            }
            throw DecryptionException.failed(e, "AES-CBC");
        }
    }

    private static byte[] decode(String str, String algorithm) {
        JavaUtilsException.requireNonNull(str, "str");

        try {
            return Base64.getDecoder().decode(str);
        } catch (IllegalArgumentException e) {
            throw DecryptionException.failed(e, algorithm);
        }
    }
}
