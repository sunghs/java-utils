package sunghs.java.utils.file;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.DownloadException;
import sunghs.java.utils.exception.FileMergeException;
import sunghs.java.utils.exception.IncompleteDownloadException;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 로컬 파일과 루프백 HTTP 서버를 사용해 다운로드와 병합을 확인합니다.<br>
 * Verifies downloads and merges using local files and a loopback HTTP server.
 */
class UrlResourceDownloaderTests {

    /**
     * 다운로드는 요청한 바이트 수만 기록하며 재시도에 실패해도 기존 파일을 보존합니다.<br>
     * A bounded download writes only the requested bytes and a failed retry keeps the previous file.
     */
    @Test
    void keepsCompletedFileOnFailedRetry(@TempDir Path directory) throws IOException {
        Path source = Files.writeString(directory.resolve("source"), "012345");
        Path target = directory.resolve("target");
        var downloader = new UrlResourceDownloader(target.toString(), 4);

        assertEquals(4, downloader.downloadOrThrow(source.toUri().toString()));
        DownloadException failure = assertThrows(DownloadException.class,
            () -> downloader.downloadOrThrow(directory.resolve("missing").toUri().toString()));
        assertEquals("download.failed", failure.getCode());
        assertInstanceOf(IOException.class, failure.getCause());
        assertEquals("0123", Files.readString(target));

        try (var files = Files.list(directory)) {
            assertEquals(2, files.count());
        }
    }

    /**
     * HTTP 요청이 성공하면 저장 크기를 반환하고 오류가 발생해도 저장한 파일을 보존합니다.<br>
     * A successful HTTP response reports its size and an error leaves the saved file intact.
     */
    @Test
    void handlesHttpStatusCodes(@TempDir Path directory) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/ok", exchange -> {
            try (exchange) {
                byte[] message = {1, 2, 3};
                exchange.sendResponseHeaders(200, message.length);
                exchange.getResponseBody().write(message);
            }
        });
        server.createContext("/truncated", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Connection", "close");
                exchange.sendResponseHeaders(200, 10);
                exchange.getResponseBody().write(1);
            }
        });
        server.createContext("/redirect", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Location", "/ok");
                exchange.sendResponseHeaders(302, -1);
            }
        });
        server.createContext("/not-modified", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(304, -1);
            }
        });
        server.createContext("/partial", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Range", "bytes 0-0/3");
                exchange.sendResponseHeaders(206, 1);
                exchange.getResponseBody().write(1);
            }
        });
        server.start();

        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path target = directory.resolve("http.bin");
            var downloader = new UrlResourceDownloader(target.toString());
            assertEquals(3, downloader.downloadOrThrow(base + "/ok"));
            assertEquals(3, downloader.downloadOrThrow(base + "/redirect"));
            assertThrows(DownloadException.class, () -> downloader.downloadOrThrow(base + "/missing"));
            assertThrows(IncompleteDownloadException.class, () -> downloader.downloadOrThrow(base + "/truncated"));
            assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(target));
            var notModified = assertThrows(DownloadException.class,
                () -> downloader.downloadOrThrow(base + "/not-modified"));
            assertEquals("download.http.status", notModified.getCode());
            assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(target));
            var partial = assertThrows(DownloadException.class, () -> downloader.downloadOrThrow(base + "/partial"));
            assertEquals("download.http.status", partial.getCode());
            assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(target));
        } finally {
            server.stop(0);
        }
    }

    /**
     * 실패한 조각을 다시 다운로드한 뒤 숫자순으로 병합할 수 있습니다.<br>
     * Retrying a failed segment enables a numeric-order merge.
     */
    @Test
    void retriesMissingSegmentAndMergesInOrder(@TempDir Path directory) throws IOException {
        Path source = Files.createDirectory(directory.resolve("origin"));
        Path destination = Files.createDirectory(directory.resolve("download folder"));
        Files.writeString(source.resolve("part9.bin"), "nine");
        Files.writeString(source.resolve("part11.bin"), "eleven");
        String prefix = source.toUri() + "part";
        var downloader = new UrlMultiResourceDownloader(2);
        downloader.setUrlMultiResourceContext(context(prefix, destination, 9, 11));
        assertEquals(List.of(prefix + "10.bin"), downloader.download());
        Files.writeString(source.resolve("part10.bin"), "ten");
        downloader.setUrlMultiResourceContext(context(prefix, destination, 10, 11));
        assertEquals(List.of(), downloader.download());
        assertEquals("nineteneleven", Files.readString(downloader.merge("bin")));
        assertEquals("nineteneleven", Files.readString(downloader.merge("bin")));
        assertThrows(FileMergeException.class, () -> downloader.merge("../bin"));
    }

    /**
     * 범위가 정수 최댓값에서 끝나도 카운터가 오버플로하지 않습니다.<br>
     * A range can end at the maximum integer without overflowing its counter.
     */
    @Test
    void handlesMaximumSegmentNumber(@TempDir Path directory) throws IOException {
        Path target = Files.createDirectory(directory.resolve("target"));
        Files.writeString(directory.resolve("part2147483647.bin"), "last");
        var downloader = new UrlMultiResourceDownloader(1);
        downloader.setUrlMultiResourceContext(
            context(directory.toUri() + "part", target, Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals(List.of(), downloader.download());
        assertEquals("last", Files.readString(target.resolve("2147483647.bin")));
    }

    /**
     * 로컬 조각 범위에 해당하는 번호가 붙은 파일 URL을 구성합니다.<br>
     * Builds numbered file URLs for a local segment range.
     */
    private static UrlMultiResourceDownloader.UrlMultiResourceContext context(
            String prefix, Path directory, int start, int end) {
        return UrlMultiResourceDownloader.UrlMultiResourceContext
            .builder()
            .beforeUrl(prefix)
            .afterUrl(".bin")
            .format("%d")
            .start(start)
            .end(end)
            .downloadPath(directory.toString())
            .build();
    }
}
