package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 다운로드 URL, 경로, 범위 또는 작업 설정이 유효하지 않을 때 발생합니다.<br>
 * Indicates an invalid download URL, path, range, or worker configuration.
 */
public final class InvalidDownloadConfigurationException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    private InvalidDownloadConfigurationException(String code, Throwable cause, Object... arguments) {
        super(code, cause, arguments);
    }

    public static InvalidDownloadConfigurationException invalidByteCount() {
        return new InvalidDownloadConfigurationException("download.count.invalid", null);
    }

    public static InvalidDownloadConfigurationException invalidUrl(Throwable cause) {
        return new InvalidDownloadConfigurationException("download.url.invalid", cause);
    }

    public static InvalidDownloadConfigurationException invalidWorkerLimit() {
        return new InvalidDownloadConfigurationException("download.batch.workers.invalid", null);
    }

    public static InvalidDownloadConfigurationException invalidBatchContext() {
        return new InvalidDownloadConfigurationException("download.batch.context.invalid", null);
    }

    public static InvalidDownloadConfigurationException invalidFileSuffix() {
        return new InvalidDownloadConfigurationException("download.batch.suffix.invalid", null);
    }

    public static InvalidDownloadConfigurationException invalidBatchPath(Throwable cause) {
        return new InvalidDownloadConfigurationException("download.batch.path.invalid", cause);
    }

    public static InvalidDownloadConfigurationException invalidNumberFormat(Throwable cause) {
        return new InvalidDownloadConfigurationException("download.batch.format.invalid", cause);
    }
}
