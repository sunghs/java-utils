package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 이진 변환의 비트 폭, 길이 또는 숫자가 유효하지 않거나 결과가 너무 길 때 발생합니다.<br>
 * Indicates an invalid bit width, input length, or digit, or an excessively large encoded result.
 */
public final class InvalidBinaryInputException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private InvalidBinaryInputException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static InvalidBinaryInputException invalidWidth() {
        return new InvalidBinaryInputException("binary.width.invalid", null);
    }

    public static InvalidBinaryInputException invalidLength() {
        return new InvalidBinaryInputException("binary.length.invalid", null);
    }

    public static InvalidBinaryInputException invalidDigit(int index) {
        return new InvalidBinaryInputException("binary.digit.invalid", null, index);
    }

    public static InvalidBinaryInputException outputTooLong() {
        return new InvalidBinaryInputException("binary.output.too-long", null);
    }
}
