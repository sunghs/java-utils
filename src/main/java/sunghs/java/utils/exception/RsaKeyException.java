package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * RSA 키를 생성하거나 인코딩·디코딩할 수 없을 때 발생합니다.<br>
 * Indicates a failure to generate, encode, or decode an RSA key.
 */
public final class RsaKeyException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private RsaKeyException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static RsaKeyException encodingUnavailable() {
        return new RsaKeyException("rsa.key.encoding.unavailable", null);
    }

    public static RsaKeyException decodingFailed(Throwable cause) {
        return new RsaKeyException("rsa.key.decode.failed", cause);
    }

    public static RsaKeyException generationFailed(Throwable cause) {
        return new RsaKeyException("rsa.key.generation.failed", cause);
    }
}
