package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 암호문이나 인증 태그가 유효하지 않거나 복호화가 실패했을 때 발생합니다.<br>
 * Indicates invalid ciphertext or authentication data, or a decryption failure.
 */
public final class DecryptionException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private DecryptionException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static DecryptionException failed(Throwable cause, String algorithm) {
        return new DecryptionException("cipher.decrypt.failed", cause, algorithm);
    }

    public static DecryptionException invalidGcmLength() {
        return new DecryptionException("aes.gcm.length.invalid", null);
    }

    public static DecryptionException invalidSeedCiphertext(Throwable cause) {
        return new DecryptionException("seed.ciphertext.invalid", cause);
    }
}
