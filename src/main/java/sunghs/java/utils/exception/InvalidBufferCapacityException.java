package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 링 버퍼 용량이 양수가 아닐 때 발생합니다.<br>
 * Indicates that a ring buffer capacity is not positive.
 */
public final class InvalidBufferCapacityException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidBufferCapacityException() {
        super("buffer.capacity.invalid", null);
    }
}
