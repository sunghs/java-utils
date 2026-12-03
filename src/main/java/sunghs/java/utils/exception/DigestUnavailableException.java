package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 요청한 해시 알고리즘을 사용할 수 없을 때 발생합니다.<br>
 * Indicates that the requested digest algorithm is unavailable.
 */
public final class DigestUnavailableException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public DigestUnavailableException(Throwable cause, String algorithm) {
        super("digest.unavailable", cause, algorithm);
    }
}
