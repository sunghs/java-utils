package sunghs.java.utils.memory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 임시 디렉터리에서 힙 덤프 생성과 정리를 확인합니다.<br>
 * Checks dump generation and cleanup in temporary directories.
 */
class HeapDumpMakerTests {

    /**
     * 덤프 생성 시 실제 HPROF 파일을 기록하고 기존 덤프를 보존합니다.<br>
     * Dump creation writes a real HPROF file and preserves earlier dumps.
     */
    @Test
    void createsDumpAlongsidePriorFile(@TempDir Path directory) throws IOException {
        Path previous = Files.writeString(directory.resolve("heap-2020-01-01-00-00-00.hprof"), "previous dump");
        var dump = new HeapDumpMaker(directory).dump(false);
        assertNotNull(dump);
        assertTrue(dump.contentLength() > 0);
        try (var stream = dump.getInputStream()) {
            assertArrayEquals("JAVA PROFILE".getBytes(java.nio.charset.StandardCharsets.US_ASCII), stream.readNBytes(12));
        }
        assertEquals("previous dump", Files.readString(previous));
    }

    /**
     * 정리 시 인식한 덤프 파일을 삭제하고 관련 없는 경로는 보존합니다.<br>
     * Cleanup removes recognized dump files while preserving unrelated paths.
     */
    @Test
    void deletesOnlyRecognizedDumpFiles(@TempDir Path directory) throws IOException {
        Path oldDump = Files.createFile(directory.resolve("heap-2020-01-01-00-00-00.hprof"));
        Path note = Files.createFile(directory.resolve("heap-notes.txt"));
        Path folder = Files.createDirectory(directory.resolve("heap-2020-01-01-00-00-01.hprof"));
        new HeapDumpMaker(directory).delete(directory);
        assertFalse(Files.exists(oldDump));
        assertTrue(Files.isRegularFile(note));
        assertTrue(Files.isDirectory(folder));
    }
}
