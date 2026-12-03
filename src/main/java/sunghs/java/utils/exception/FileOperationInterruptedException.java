package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 다운로드 또는 파일 쓰기 작업이 중단되었을 때 발생합니다.<br>
 * Indicates that a download or file write was interrupted.
 */
public final class FileOperationInterruptedException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private FileOperationInterruptedException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static FileOperationInterruptedException fileWrite() {
        return new FileOperationInterruptedException("file.write.interrupted", null);
    }

    public static FileOperationInterruptedException download() {
        return new FileOperationInterruptedException("download.interrupted", null);
    }

    public static FileOperationInterruptedException downloadBatch(Throwable cause) {
        return new FileOperationInterruptedException("download.batch.interrupted", cause);
    }
}
