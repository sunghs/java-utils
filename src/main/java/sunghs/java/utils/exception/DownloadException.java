package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 리소스 다운로드 또는 일괄 다운로드 작업에 실패했을 때 발생합니다.<br>
 * Indicates a failure to download a resource or complete a download batch.
 */
public final class DownloadException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private DownloadException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static DownloadException failed(Throwable cause) {
        return new DownloadException("download.failed", cause);
    }

    public static DownloadException unexpectedHttpStatus(int status) {
        return new DownloadException("download.http.status", null, status);
    }

    public static DownloadException workerFailed(Throwable cause) {
        return new DownloadException("download.batch.worker.failed", cause);
    }
}
