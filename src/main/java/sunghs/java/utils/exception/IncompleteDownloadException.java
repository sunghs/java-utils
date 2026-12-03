package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 예상한 바이트 수를 받기 전에 전송이 끝났을 때 발생합니다.<br>
 * Indicates that a transfer ended before the expected byte count was received.
 */
public final class IncompleteDownloadException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public IncompleteDownloadException() {
        super("download.incomplete", null);
    }
}
