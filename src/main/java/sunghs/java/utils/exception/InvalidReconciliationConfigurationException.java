package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 정합성 검증을 시작할 수 없는 설정 오류입니다.<br>
 * Indicates invalid settings that prevent a reconciliation run from starting.
 */
public final class InvalidReconciliationConfigurationException extends JavaUtilsException {
    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidReconciliationConfigurationException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }
}
