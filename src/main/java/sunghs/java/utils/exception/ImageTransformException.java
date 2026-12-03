package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 이미지의 크기 조절이나 회전에 실패했을 때 발생합니다.<br>
 * Indicates a failure to resize or rotate an image.
 */
public final class ImageTransformException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private ImageTransformException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static ImageTransformException resizeFailed(Throwable cause) {
        return new ImageTransformException("image.resize.failed", cause);
    }

    public static ImageTransformException rotationFailed(Throwable cause) {
        return new ImageTransformException("image.rotation.failed", cause);
    }
}
