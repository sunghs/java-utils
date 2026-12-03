package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 암호화 작업에 실패했을 때 발생합니다.<br>
 * Indicates that an encryption operation failed.
 */
public final class EncryptionException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public EncryptionException(Throwable cause, String algorithm) {
        super("cipher.encrypt.failed", cause, algorithm);
    }
}
