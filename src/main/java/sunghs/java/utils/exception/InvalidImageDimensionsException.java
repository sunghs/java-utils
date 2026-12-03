package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 요청한 이미지 너비나 높이가 양수가 아닐 때 발생합니다.<br>
 * Indicates that a requested image width or height is not positive.
 */
public final class InvalidImageDimensionsException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidImageDimensionsException() {
        super("image.dimensions.invalid", null);
    }
}
