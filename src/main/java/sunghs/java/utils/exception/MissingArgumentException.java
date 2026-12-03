package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 필수 인수가 null일 때 발생합니다.<br>
 * Indicates that a required argument is null.
 */
public final class MissingArgumentException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public MissingArgumentException(String parameter) {
        super("argument.required", null, parameter);
    }
}
