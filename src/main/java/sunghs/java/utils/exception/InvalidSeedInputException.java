package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * SEED 작업의 키, IV 또는 메시지 범위가 유효하지 않을 때 발생합니다.<br>
 * Indicates an invalid key, IV, or message range for a SEED operation.
 */
public final class InvalidSeedInputException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidSeedInputException() {
        super("seed.input.invalid", null);
    }
}
