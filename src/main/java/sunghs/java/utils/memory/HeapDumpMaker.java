package sunghs.java.utils.memory;

import sunghs.java.utils.exception.InvalidHeapDumpDirectoryException;
import sunghs.java.utils.exception.JavaUtilsException;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;

/**
 * HotSpot 힙 덤프를 생성하고 생성된 덤프를 명시적으로 삭제할 수 있습니다.<br>
 * Writes HotSpot heap dumps and supports explicit cleanup of generated dumps.
 */
@Slf4j
public class HeapDumpMaker {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");
    private static final Pattern DUMP_NAME = Pattern.compile(
        "heap-\\d{4}(?:-\\d{2}){5}(?:-[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})?\\.hprof");
    private static final Object DUMP_LOCK = new Object();

    private final Path directory;

    public HeapDumpMaker() {
        this(Path.of("heap"));
    }

    public HeapDumpMaker(Path directory) {
        try {
            this.directory = JavaUtilsException.requireNonNull(directory, "directory")
                .toAbsolutePath()
                .normalize();
        } catch (SecurityException e) {
            throw new InvalidHeapDumpDirectoryException(e);
        }
    }

    public Resource dump() {
        return dump(false);
    }

    /**
     * 고유한 이름의 덤프를 생성합니다. live가 true이면 살아 있는 객체만 포함합니다.
     * JVM이 덤프를 생성할 수 없으면 null을 반환합니다.<br>
     * Writes a uniquely named dump. When live is true, includes only live objects.
     * Returns null if the JVM cannot create the dump.
     */
    public Resource dump(boolean live) {
        synchronized (DUMP_LOCK) {
            try {
                HotSpotDiagnosticMXBean bean = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
                if (bean == null) {
                    log.error(JavaUtilsException.message("heap.jvm.unsupported"));
                    return null;
                }

                Path path = directory.resolve("heap-" + LocalDateTime.now().format(TIMESTAMP)
                    + "-" + UUID.randomUUID() + ".hprof");
                Files.createDirectories(directory);

                try {
                    bean.dumpHeap(path.toString(), live);
                } catch (IOException | RuntimeException e) {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException | SecurityException cleanupFailure) {
                        e.addSuppressed(cleanupFailure);
                    }
                    throw e;
                }
                return new UrlResource(path.toUri());
            } catch (IOException | RuntimeException e) {
                log.error(JavaUtilsException.message("heap.dump.failed"), e);
                return null;
            }
        }
    }

    /**
     * 지정한 디렉터리의 힙 덤프를 삭제하며 이전 형식의 파일명도 인식합니다.<br>
     * Deletes generated heap dumps in the given directory, including legacy names.
     */
    public void delete(Path directory) {
        JavaUtilsException.requireNonNull(directory, "directory");

        synchronized (DUMP_LOCK) {
            try (Stream<Path> paths = Files.list(directory)) {
                paths
                    .filter(path -> DUMP_NAME.matcher(path.getFileName().toString()).matches())
                    .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .forEach(HeapDumpMaker::deleteDump);
            } catch (IOException | UncheckedIOException | SecurityException e) {
                log.error(JavaUtilsException.message("heap.list.failed"), e);
            }
        }
    }

    private static void deleteDump(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException | SecurityException e) {
            log.error(JavaUtilsException.message("heap.delete.failed", path), e);
        }
    }
}
