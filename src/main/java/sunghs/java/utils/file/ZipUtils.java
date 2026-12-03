package sunghs.java.utils.file;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.MessageFormat;
import java.util.HashSet;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import static java.nio.file.FileVisitResult.CONTINUE;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

/**
 * JDK 표준 API만 사용해 UTF-8 ZIP 파일을 압축하고 풉니다.<br>
 * Zip and extract UTF-8 archives using only the JDK.
 */
public final class ZipUtils {

    private static final long DEFAULT_MAX_BYTES = 1L << 30;
    private static final int DEFAULT_MAX_ENTRIES = 10_000;

    private ZipUtils() {
    }

    /**
     * 파일을 이름 그대로 압축하거나 빈 하위 디렉터리를 포함해 디렉터리 내용을 압축합니다.<br>
     * Zips a file by name or the contents of a directory, including empty subdirectories.
     *
     * @param source 심볼릭 링크가 없는 일반 파일 또는 디렉터리<br>
     *     regular file or directory without symbolic links
     * @param archive 원본 트리 밖의 기존 디렉터리에 만들 새 ZIP 파일<br>
     *     new ZIP file in an existing directory outside the source tree
     * @throws IOException 원본을 읽을 수 없거나 ZIP을 생성할 수 없는 경우<br>
     *     if the source cannot be read or the archive cannot be created
     */
    public static void zip(Path source, Path archive) throws IOException {
        if (Files.isSymbolicLink(source)) {
            throw new IOException(message("zip.source.symlink", source));
        }

        Path input = source.toRealPath();
        Path target = newTarget(archive);
        if (target.startsWith(input)) {
            throw new IOException(message("zip.target.inside-source", target));
        }

        Path staging = Files.createTempFile(target.getParent(), ".zip-", ".tmp");

        try {
            try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(staging)))) {
                if (Files.isDirectory(input)) {
                    zipDirectory(input, zip);
                } else {
                    zipFile(input, input.getFileName().toString(), zip);
                }
            }
            Files.move(staging, target);
        } catch (IOException | RuntimeException failure) {
            cleanUp(staging, failure);
            throw failure;
        }
    }

    /**
     * 1 GiB와 10,000개 항목을 한도로 새 디렉터리에 압축을 풉니다.<br>
     * Extracts into a new directory with limits of 1 GiB and 10,000 entries.
     *
     * @param archive 읽을 ZIP 파일<br>
     *     ZIP file to read
     * @param directory 기존 상위 디렉터리 아래에 만들 새 디렉터리<br>
     *     new directory under an existing parent
     * @throws IOException ZIP이 유효하지 않거나 한도를 초과했거나 압축 해제에 실패한 경우<br>
     *     if the archive is invalid, a limit is exceeded, or extraction fails
     */
    public static void unzip(Path archive, Path directory) throws IOException {
        unzip(archive, directory, DEFAULT_MAX_BYTES, DEFAULT_MAX_ENTRIES);
    }

    /**
     * 새 디렉터리에 압축을 풀고 모든 항목을 검증한 뒤 결과를 최종 경로로 옮깁니다.<br>
     * Extracts into a new directory and publishes it only after validating all entries.
     *
     * @param archive 읽을 ZIP 파일<br>
     *     ZIP file to read
     * @param directory 기존 상위 디렉터리 아래에 만들 새 디렉터리<br>
     *     new directory under an existing parent
     * @param maxBytes 압축 해제 후 전체 바이트 수의 최댓값<br>
     *     maximum total uncompressed bytes
     * @param maxEntries 디렉터리를 포함한 최대 항목 수<br>
     *     maximum number of entries, including directories
     * @throws IllegalArgumentException 한도 중 하나라도 음수인 경우<br>
     *     if either limit is negative
     * @throws IOException ZIP이 유효하지 않거나 한도를 초과했거나 압축 해제에 실패한 경우<br>
     *     if the archive is invalid, a limit is exceeded, or extraction fails
     */
    public static void unzip(Path archive, Path directory, long maxBytes, int maxEntries) throws IOException {
        if (maxBytes < 0 || maxEntries < 0) {
            throw new IllegalArgumentException(message("zip.limits.invalid"));
        }

        Path target = newTarget(directory);
        Path staging = Files.createTempDirectory(target.getParent(), ".unzip-");

        try {
            try (ZipFile zip = new ZipFile(archive.toFile())) {
                extract(zip, staging, maxBytes, maxEntries);
            }
            Files.move(staging, target);
        } catch (IOException | RuntimeException failure) {
            cleanUp(staging, failure);
            throw failure;
        }
    }

    /**
     * 기존 상위 디렉터리의 실제 경로를 구하고 대상 경로를 사용할 수 있는지 확인합니다.<br>
     * Resolves the existing parent and checks that the destination is available.
     */
    private static Path newTarget(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (absolute.getParent() == null) {
            throw new FileAlreadyExistsException(absolute.toString(), null, message("zip.target.exists"));
        }
        Path target = absolute.getParent()
            .toRealPath()
            .resolve(absolute.getFileName());
        if (Files.exists(target, NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(target.toString(), null, message("zip.target.exists"));
        }
        return target;
    }

    /**
     * 원본 루트를 기준으로 디렉터리와 그 안의 파일 항목을 기록합니다.<br>
     * Writes directory entries and their files relative to the source root.
     */
    private static void zipDirectory(Path root, ZipOutputStream zip) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            /**
             * 각 하위 디렉터리 항목을 그 안의 내용보다 먼저 기록합니다.<br>
             * Writes each subdirectory before its contents.
             */
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
                    throws IOException {
                if (!dir.equals(root)) {
                    String name = zipName(root, dir) + "/";
                    entryPath(root, name);
                    zip.putNextEntry(new ZipEntry(name));
                    zip.closeEntry();
                }
                return CONTINUE;
            }

            /**
             * 일반 파일을 상대 경로로 추가합니다.<br>
             * Adds a regular file using its relative path.
             */
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                zipFile(file, zipName(root, file), zip);
                return CONTINUE;
            }
        });
    }

    /**
     * 운영체제와 관계없이 ZIP의 경로 구분자를 사용합니다.<br>
     * Uses ZIP separators regardless of the operating system.
     */
    private static String zipName(Path root, Path path) {
        return root.relativize(path)
            .toString()
            .replace(path.getFileSystem().getSeparator(), "/");
    }

    /**
     * 심볼릭 링크를 따라가지 않고 일반 파일을 ZIP 항목 하나로 복사합니다.<br>
     * Streams a regular file into one ZIP entry without following symbolic links.
     */
    private static void zipFile(Path file, String name, ZipOutputStream zip) throws IOException {
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) {
            throw new IOException(message("zip.source.not-regular", file));
        }
        entryPath(file.getParent(), name);
        zip.putNextEntry(new ZipEntry(name));

        try (InputStream input = Files.newInputStream(file, NOFOLLOW_LINKS)) {
            input.transferTo(zip);
        }
        zip.closeEntry();
    }

    /**
     * 루트 밖의 경로와 플랫폼에 따라 다르게 해석될 수 있는 항목 이름을 거부합니다.<br>
     * Rejects paths outside the root and entry names that are ambiguous across platforms.
     */
    private static Path entryPath(Path root, String name) throws ZipException {
        String relative = name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
        if (relative.indexOf('\\') >= 0 || relative.indexOf(':') >= 0) {
            throw new ZipException(message("zip.entry.path.invalid", name));
        }
        Path result = root;
        for (String component : relative.split("/", -1)) {
            if (component.isEmpty() || component.endsWith(".") || component.endsWith(" ")) {
                throw new ZipException(message("zip.entry.path.invalid", name));
            }

            try {
                result = result.resolve(component);
            } catch (InvalidPathException failure) {
                ZipException invalid = new ZipException(message("zip.entry.path.invalid", name));
                invalid.initCause(failure);
                throw invalid;
            }
        }
        if (!result.startsWith(root) || result.equals(root)) {
            throw new ZipException(message("zip.entry.path.invalid", name));
        }
        return result;
    }

    /**
     * 임시 디렉터리에 압축을 풀면서 남은 바이트 한도를 추적합니다.<br>
     * Extracts entries into the staging directory and tracks the remaining byte budget.
     */
    private static void extract(ZipFile zip, Path staging, long remaining, int maxEntries) throws IOException {
        if (zip.size() > maxEntries) {
            throw new ZipException(message("zip.entries.limit"));
        }

        Set<Path> visited = new HashSet<>();
        byte[] buffer = new byte[8192];
        for (var entries = zip.entries(); entries.hasMoreElements();) {
            ZipEntry entry = entries.nextElement();
            Path path = entryPath(staging, entry.getName());
            if (!visited.add(path)) {
                throw new ZipException(message("zip.entry.duplicate", entry.getName()));
            }
            if (entry.isDirectory()) {
                if (entry.getSize() != 0 || entry.getCrc() != 0) {
                    throw new ZipException(message("zip.directory.contains-data", entry.getName()));
                }
                Files.createDirectories(path);
            } else {
                Files.createDirectories(path.getParent());
                remaining -= extractFile(zip, entry, path, buffer, remaining);
            }
        }
    }

    /**
     * 파일 하나를 기록하고 압축 해제된 크기와 CRC를 모두 검증합니다.<br>
     * Writes one file and verifies both its uncompressed size and CRC.
     */
    private static long extractFile(ZipFile zip, ZipEntry entry, Path path, byte[] buffer, long remaining)
            throws IOException {
        if (entry.getSize() > remaining) {
            throw new ZipException(message("zip.bytes.limit"));
        }
        CRC32 crc = new CRC32();
        long written = 0;

        try (InputStream input = zip.getInputStream(entry);
             OutputStream output = Files.newOutputStream(path, CREATE_NEW, WRITE)) {
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (count > remaining - written) {
                    throw new ZipException(message("zip.bytes.limit"));
                }
                output.write(buffer, 0, count);
                crc.update(buffer, 0, count);
                written += count;
            }
        }

        if (written != entry.getSize() || crc.getValue() != entry.getCrc()) {
            throw new ZipException(message("zip.entry.integrity.failed", entry.getName()));
        }
        return written;
    }

    /**
     * 공용 리소스에서 ZIP 예외 메시지를 읽고 인수를 적용합니다.<br>
     * Formats a ZIP exception message loaded from the shared resource bundle.
     */
    private static String message(String code, Object... arguments) {
        ResourceBundle messages = ResourceBundle.getBundle("sunghs.java.utils.exception.messages", Locale.ROOT);
        return new MessageFormat(messages.getString(code), Locale.ROOT).format(arguments);
    }

    /**
     * 원래 예외를 보존하면서 임시 데이터를 정리합니다.<br>
     * Removes staging data while preserving the original failure.
     */
    private static void cleanUp(Path staging, Exception failure) {
        try {
            Files.walkFileTree(staging, new SimpleFileVisitor<Path>() {
                /**
                 * 임시 파일을 삭제합니다.<br>
                 * Deletes a staged file.
                 */
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                        throws IOException {
                    Files.delete(file);
                    return CONTINUE;
                }

                /**
                 * 하위 항목을 먼저 삭제한 뒤 임시 디렉터리를 삭제합니다.<br>
                 * Deletes the staging directory after its children.
                 */
                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException error)
                        throws IOException {
                    if (error != null) {
                        throw error;
                    }
                    Files.delete(dir);
                    return CONTINUE;
                }
            });
        } catch (IOException | SecurityException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }
}
