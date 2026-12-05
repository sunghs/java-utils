package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 지원하는 불변 값으로 식별키를 구성할 수 없음을 나타냅니다.<br>
 * Indicates that an identifier cannot be built from the supported immutable values.
 */
public final class InvalidReconciliationKeyException extends JavaUtilsException {
    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidReconciliationKeyException() {
        super("reconcile.key.invalid", null);
    }
}
