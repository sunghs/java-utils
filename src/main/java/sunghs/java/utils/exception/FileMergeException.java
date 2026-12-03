package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 병합 설정이 잘못되었거나 대상 파일을 병합할 수 없을 때 발생합니다.<br>
 * Indicates invalid merge settings or a failure to merge source files.
 */
public final class FileMergeException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private FileMergeException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static FileMergeException missingContext() {
        return new FileMergeException("merge.context.required", null);
    }

    public static FileMergeException invalidExtension() {
        return new FileMergeException("merge.extension.invalid", null);
    }

    public static FileMergeException missingFiles(String extension) {
        return new FileMergeException("merge.files.missing", null, extension);
    }

    public static FileMergeException failed(Throwable cause) {
        return new FileMergeException("merge.failed", cause);
    }
}
