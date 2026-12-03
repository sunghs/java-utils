package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 출력 경로가 파일을 가리킬 수 없을 때 발생합니다.<br>
 * Indicates that the output path cannot refer to a file.
 */
public final class InvalidOutputPathException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidOutputPathException() {
        super("file.output.path.invalid", null);
    }
}
