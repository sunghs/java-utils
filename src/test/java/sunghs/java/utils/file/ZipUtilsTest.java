package sunghs.java.utils.file;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ZIP 호환성, 경로 검사, 한도 적용, 임시 파일 정리를 확인합니다.<br>
 * Verifies ZIP interoperability, safe paths, limit handling, and cleanup.
 */
class ZipUtilsTest {

    /**
     * 디렉터리를 압축한 뒤 풀어도 하위 파일, 유니코드 이름, 빈 디렉터리가 보존됩니다.<br>
     * A tree round trip retains nested files, Unicode names, and empty directories.
     */
    @Test
    void roundTripsDirectoryContents(@TempDir Path directory) throws IOException {
        Path source = Files.createDirectory(directory.resolve("source"));
        Path nested = Files.createDirectory(source.resolve("하위"));
        Files.createDirectory(nested.resolve("empty"));
        byte[] contents = {0, 1, (byte) 255};
        Files.write(nested.resolve("자료.bin"), contents);
        Path archive = directory.resolve("archive.zip");

        ZipUtils.zip(source, archive);

        try (ZipFile zip = new ZipFile(archive.toFile())) {
            assertNotNull(zip.getEntry("하위/자료.bin"));
            assertTrue(zip.getEntry("하위/empty/").isDirectory());
        }
        Path target = directory.resolve("extracted");
        ZipUtils.unzip(archive, target);
        assertArrayEquals(contents, Files.readAllBytes(target.resolve("하위/자료.bin")));
        assertTrue(Files.isDirectory(target.resolve("하위/empty")));
    }

    /**
     * 단일 파일은 이름을 유지하며, 빈 원본 디렉터리도 유효한 ZIP을 생성합니다.<br>
     * A single file retains its base name and an empty source tree yields a valid ZIP.
     */
    @Test
    void zipsSingleFilesAndEmptyTrees(@TempDir Path directory) throws IOException {
        Path source = Files.writeString(directory.resolve("source.txt"), "one");
        Path archive = directory.resolve("single.zip");
        ZipUtils.zip(source, archive);
        Path target = directory.resolve("single");
        ZipUtils.unzip(archive, target);
        assertEquals("one", Files.readString(target.resolve("source.txt")));

        Path empty = Files.createDirectory(directory.resolve("empty"));
        Path emptyArchive = directory.resolve("empty.zip");
        ZipUtils.zip(empty, emptyArchive);
        Path emptyTarget = directory.resolve("extracted-empty");
        ZipUtils.unzip(emptyArchive, emptyTarget, 0, 0);

        try (var files = Files.list(emptyTarget)) {
            assertEquals(0, files.count());
        }
    }

    /**
     * 기존 대상 경로는 변경되지 않으며 ZIP에 자기 자신을 포함할 수 없습니다.<br>
     * Destinations remain untouched and an archive cannot include itself.
     */
    @Test
    void rejectsExistingTargetsAndOutputInsideSource(@TempDir Path directory) throws IOException {
        Path source = Files.createDirectory(directory.resolve("source"));
        Path existing = Files.writeString(directory.resolve("existing.zip"), "keep");
        var alreadyExists = assertThrows(FileAlreadyExistsException.class, () -> ZipUtils.zip(source, existing));
        assertEquals("ZIP destination already exists", alreadyExists.getReason());
        assertEquals("keep", Files.readString(existing));
        assertThrows(IOException.class, () -> ZipUtils.zip(source, source.resolve("inside.zip")));
        assertFalse(Files.exists(source.resolve("inside.zip")));

        Path archive = directory.resolve("empty.zip");
        ZipUtils.zip(source, archive);
        assertThrows(FileAlreadyExistsException.class, () -> ZipUtils.unzip(archive, source));
        assertTrue(Files.isDirectory(source));
    }

    /**
     * 잘못된 경로가 있으면 압축 해제를 중단하고 임시 결과를 모두 삭제합니다.<br>
     * Invalid paths abort extraction and remove all staged output.
     */
    @ParameterizedTest
    @ValueSource(strings = {"../outside.txt", "/outside.txt", "C:/outside.txt", "dir\\..\\outside.txt",
        "dir/../outside.txt", "dir//file.txt", "dir/.. /outside.txt"})
    void rejectsUnsafeEntryPaths(String name, @TempDir Path directory) throws IOException {
        Path archive = archiveWith(directory, "valid.txt", name);
        Path target = directory.resolve("output");
        var failure = assertThrows(ZipException.class, () -> ZipUtils.unzip(archive, target));
        assertEquals("Invalid ZIP entry path: " + name, failure.getMessage());
        assertFalse(Files.exists(directory.resolve("outside.txt")));
        assertArchiveIsOnlyFile(directory);
    }

    /**
     * 파일과 디렉터리 경로가 충돌하면 대상 경로에 결과를 생성하지 않습니다.<br>
     * File and directory conflicts leave the destination unused.
     */
    @Test
    void rejectsConflictingEntryPaths(@TempDir Path directory) throws IOException {
        Path archive = archiveWith(directory, "item", "item/child");
        assertThrows(IOException.class, () -> ZipUtils.unzip(archive, directory.resolve("output")));
        assertArchiveIsOnlyFile(directory);
    }

    /**
     * 다른 도구가 만든 ZIP에서 상위 디렉터리 항목이 생략되어도 처리합니다.<br>
     * ZIPs from other tools can omit explicit entries for parent directories.
     */
    @Test
    void createsImplicitParentDirectories(@TempDir Path directory) throws IOException {
        Path archive = archiveWith(directory, "one/two/file.txt");
        Path target = directory.resolve("output");
        ZipUtils.unzip(archive, target);
        assertArrayEquals(new byte[]{42}, Files.readAllBytes(target.resolve("one/two/file.txt")));
    }

    /**
     * 바이트 수와 항목 수는 한도와 같아도 허용하며 실패 시 불완전한 파일을 남기지 않습니다.<br>
     * Byte and entry limits are inclusive and failures leave no partial files.
     */
    @Test
    void enforcesEntryAndTotalByteLimits(@TempDir Path directory) throws IOException {
        Path archive = archiveWith(directory, "file.txt", "second.txt");
        Path target = directory.resolve("output");
        assertThrows(ZipException.class, () -> ZipUtils.unzip(archive, target, 1, 2));
        assertThrows(ZipException.class, () -> ZipUtils.unzip(archive, target, 2, 1));
        var invalidLimits = assertThrows(IllegalArgumentException.class,
            () -> ZipUtils.unzip(archive, target, -1, 2));
        assertEquals("ZIP limits must be nonnegative", invalidLimits.getMessage());
        assertArchiveIsOnlyFile(directory);
        ZipUtils.unzip(archive, target, 2, 2);
        assertEquals(1, Files.size(target.resolve("second.txt")));
    }

    /**
     * ZIP을 읽을 수 있어도 항목 데이터가 손상되면 CRC 검사에 실패합니다.<br>
     * A readable ZIP with a corrupted payload fails the CRC check.
     */
    @Test
    void rejectsCorruptStoredEntry(@TempDir Path directory) throws IOException {
        Path archive = directory.resolve("corrupt.zip");
        var entry = new ZipEntry("entry");
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(1);
        CRC32 crc = new CRC32();
        crc.update(7);
        entry.setCrc(crc.getValue());

        try (var output = new ZipOutputStream(Files.newOutputStream(archive))) {
            output.putNextEntry(entry);
            output.write(7);
            output.closeEntry();
        }
        byte[] bytes = Files.readAllBytes(archive);
        var header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int dataOffset = 30 + Short.toUnsignedInt(header.getShort(26)) + Short.toUnsignedInt(header.getShort(28));
        bytes[dataOffset] = 8;
        Files.write(archive, bytes);

        assertThrows(ZipException.class, () -> ZipUtils.unzip(archive, directory.resolve("output")));
        assertArchiveIsOnlyFile(directory);
    }

    /**
     * ZIP 형식이 아닌 입력은 결과가 최종 경로에 생성되기 전에 실패합니다.<br>
     * A non-ZIP input fails before any output is published.
     */
    @Test
    void rejectsNonZipInput(@TempDir Path directory) throws IOException {
        Path archive = Files.writeString(directory.resolve("bad.zip"), "not a zip");
        assertThrows(ZipException.class, () -> ZipUtils.unzip(archive, directory.resolve("output")));
        assertArchiveIsOnlyFile(directory);
    }

    /**
     * 실제 압축 구현을 사용하지 않고 테스트용 ZIP을 생성합니다.<br>
     * Creates a ZIP fixture independently of the production writer.
     */
    private static Path archiveWith(Path directory, String... names) throws IOException {
        Path archive = directory.resolve("fixture.zip");

        try (var output = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (String name : names) {
                output.putNextEntry(new ZipEntry(name));
                output.write(42);
                output.closeEntry();
            }
        }
        return archive;
    }

    /**
     * 최종 결과와 임시 파일이 모두 남아 있지 않은지 확인합니다.<br>
     * Confirms no final output or temporary staging files remain.
     */
    private static void assertArchiveIsOnlyFile(Path directory) throws IOException {
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
    }
}
