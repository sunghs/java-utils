package sunghs.java.utils.file;

import sunghs.java.utils.exception.FileOperationInterruptedException;
import sunghs.java.utils.exception.InvalidOutputPathException;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * 파일 쓰기를 임시 파일에 수행하고 성공한 결과를 대상 경로에 반영합니다.<br>
 * Stages file writes and publishes the result at the destination after a successful write.
 */
final class StagedFile {

    private StagedFile() {
    }

    /**
     * 임시 출력 스트림에 데이터를 기록하고 결과를 반환합니다.<br>
     * Writes data to the staged output stream and returns a result.
     */
    @FunctionalInterface
    interface Writer<T> {
        T write(OutputStream output) throws IOException;
    }

    static <T> T write(Path target, Writer<T> writer) throws IOException {
        Path destination = target.toAbsolutePath()
            .normalize();
        if (destination.getParent() == null) {
            throw new InvalidOutputPathException();
        }

        Path temporaryFile = Files.createTempFile(destination.getParent(), ".java-utils-", ".part");

        try {
            T result;

            try (OutputStream output = Files.newOutputStream(temporaryFile)) {
                result = writer.write(output);
            }

            if (Thread.currentThread().isInterrupted()) {
                throw FileOperationInterruptedException.fileWrite();
            }

            try {
                Files.move(temporaryFile, destination,
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            return result;
        } catch (IOException | RuntimeException | Error e) {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException | SecurityException cleanupFailure) {
                e.addSuppressed(cleanupFailure);
            }
            throw e;
        }
    }
}
