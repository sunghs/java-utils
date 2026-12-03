package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 힙 덤프 저장 디렉터리의 경로를 확인할 수 없을 때 발생합니다.<br>
 * Indicates that the heap dump directory could not be resolved.
 */
public final class InvalidHeapDumpDirectoryException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidHeapDumpDirectoryException(Throwable cause) {
        super("heap.directory.invalid", cause);
    }
}
