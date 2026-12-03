package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 암호화 키의 길이, 유형 또는 용도가 작업의 요구사항과 맞지 않을 때 발생합니다.<br>
 * Indicates that a key has the wrong length, type, or role for a cryptographic operation.
 */
public final class InvalidCipherKeyException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private InvalidCipherKeyException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static InvalidCipherKeyException aes128() {
        return new InvalidCipherKeyException("aes.key.invalid", null);
    }

    public static InvalidCipherKeyException seed128() {
        return new InvalidCipherKeyException("seed.key.invalid", null);
    }

    public static InvalidCipherKeyException rsaKeyType() {
        return new InvalidCipherKeyException("rsa.key.type.invalid", null);
    }

    public static InvalidCipherKeyException rsaPublicKeyRequired() {
        return new InvalidCipherKeyException("rsa.key.public.required", null);
    }

    public static InvalidCipherKeyException rsaPrivateKeyRequired() {
        return new InvalidCipherKeyException("rsa.key.private.required", null);
    }
}
