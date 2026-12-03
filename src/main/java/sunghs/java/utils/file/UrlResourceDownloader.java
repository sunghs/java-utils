package sunghs.java.utils.file;

import sunghs.java.utils.exception.DownloadException;
import sunghs.java.utils.exception.FileOperationInterruptedException;
import sunghs.java.utils.exception.IncompleteDownloadException;
import sunghs.java.utils.exception.InvalidDownloadConfigurationException;
import sunghs.java.utils.exception.JavaUtilsException;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URLConnection;
import java.nio.file.Path;

/**
 * URL의 리소스 하나를 로컬 파일로 다운로드합니다.<br>
 * Downloads one URL to a local file.
 */
@Slf4j
public class UrlResourceDownloader {

    private static final int DEFAULT_TIMEOUT_MILLIS = 15_000;
    private static final int BUFFER_SIZE = 8192;

    private final long count;
    private final String fileName;

    public UrlResourceDownloader(String fileName) {
        this(fileName, Long.MAX_VALUE);
    }

    public UrlResourceDownloader(String fileName, long count) {
        if (count < 0) {
            throw InvalidDownloadConfigurationException.invalidByteCount();
        }

        this.fileName = JavaUtilsException.requireNonNull(fileName, "fileName");
        this.count = count;
    }

    public String getFileName() {
        return fileName;
    }

    public long getCount() {
        return count;
    }

    public void download(String urlString) {
        try {
            downloadOrThrow(urlString);
        } catch (JavaUtilsException e) {
            log.error(e.getMessage(), e);
        }
    }

    /**
     * 최대 count바이트를 다운로드하고 전송에 성공하면 대상 파일을 교체합니다.<br>
     * Downloads up to count bytes and replaces the destination after a successful transfer.
     *
     * @return 기록한 바이트 수<br>
     *     the number of bytes written
     * @throws JavaUtilsException URL이 잘못되었거나 다운로드에 실패한 경우<br>
     *     if the URL is invalid or the download fails
     */
    public long downloadOrThrow(String urlString) {
        JavaUtilsException.requireNonNull(urlString, "urlString");

        URLConnection connection;

        try {
            connection = URI.create(urlString)
                .toURL()
                .openConnection();
        } catch (IllegalArgumentException | MalformedURLException e) {
            throw InvalidDownloadConfigurationException.invalidUrl(e);
        } catch (IOException | SecurityException e) {
            throw DownloadException.failed(e);
        }

        connection.setConnectTimeout(DEFAULT_TIMEOUT_MILLIS);
        connection.setReadTimeout(DEFAULT_TIMEOUT_MILLIS);
        connection.setUseCaches(false);

        try {
            if (connection instanceof HttpURLConnection httpConnection) {
                int status = httpConnection.getResponseCode();
                if (status < 200 || status >= 300 || status == HttpURLConnection.HTTP_PARTIAL) {
                    throw DownloadException.unexpectedHttpStatus(status);
                }
            }

            return StagedFile.write(Path.of(fileName), output -> {
                try (InputStream input = connection.getInputStream()) {
                    long expected = connection.getContentLengthLong();
                    long written = copy(input, output, count);
                    if (expected >= 0 && written < Math.min(count, expected)) {
                        throw new IncompleteDownloadException();
                    }
                    return written;
                }
            });
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            throw DownloadException.failed(e);
        } finally {
            if (connection instanceof HttpURLConnection httpConnection) {
                httpConnection.disconnect();
            }
        }
    }

    private static long copy(InputStream input, OutputStream output, long limit) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long written = 0;
        while (written < limit) {
            if (Thread.currentThread().isInterrupted()) {
                throw FileOperationInterruptedException.download();
            }

            int bytesRead = input.read(buffer, 0, (int) Math.min(buffer.length, limit - written));
            if (bytesRead == -1) {
                break;
            }
            output.write(buffer, 0, bytesRead);
            written += bytesRead;
        }
        return written;
    }
}
