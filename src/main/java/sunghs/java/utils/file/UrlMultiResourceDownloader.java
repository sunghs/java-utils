package sunghs.java.utils.file;

import sunghs.java.utils.exception.DownloadException;
import sunghs.java.utils.exception.FileMergeException;
import sunghs.java.utils.exception.FileOperationInterruptedException;
import sunghs.java.utils.exception.InvalidDownloadConfigurationException;
import sunghs.java.utils.exception.JavaUtilsException;

import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 시작과 끝 번호를 모두 포함한 리소스 범위를 지정한 동시 작업 수 안에서 다운로드합니다.<br>
 * Downloads an inclusive range of numbered resources with bounded parallelism.
 */
@Slf4j
public class UrlMultiResourceDownloader {

    private static final Pattern NUMBER = Pattern.compile("[0-9]+");

    private final int workerLimit;
    private volatile UrlMultiResourceContext urlMultiResourceContext;

    public UrlMultiResourceDownloader() {
        this(1);
    }

    public UrlMultiResourceDownloader(final int workerLimit) {
        if (workerLimit < 1) {
            throw InvalidDownloadConfigurationException.invalidWorkerLimit();
        }

        this.workerLimit = workerLimit;
    }

    public void setUrlMultiResourceContext(UrlMultiResourceContext context) {
        if (context == null || context.start < 0 || context.end < context.start
                || context.beforeUrl == null || context.beforeUrl.isBlank()
                || context.downloadPath == null || context.downloadPath.isBlank()) {
            throw InvalidDownloadConfigurationException.invalidBatchContext();
        }

        String suffix = fileSuffix(context);
        if (suffix.contains("/") || suffix.contains("\\") || suffix.contains(":")) {
            throw InvalidDownloadConfigurationException.invalidFileSuffix();
        }

        try {
            Path.of(context.downloadPath);
            Path.of("0" + suffix);
        } catch (IllegalArgumentException e) {
            throw InvalidDownloadConfigurationException.invalidBatchPath(e);
        }

        try {
            resourceUrl(context, context.start);
        } catch (IllegalArgumentException e) {
            throw InvalidDownloadConfigurationException.invalidNumberFormat(e);
        }

        this.urlMultiResourceContext = context;
    }

    /**
     * 실패한 URL을 리소스 번호 순으로 반환합니다. 작업이 중단되면 남은 작업을 취소하고
     * 호출 스레드의 인터럽트 상태를 복원합니다.<br>
     * Returns failed URLs ordered by their resource number. On interruption,
     * cancels the remaining work and restores the caller's interrupt status.
     *
     * @throws JavaUtilsException 일괄 작업이 중단되거나 작업 스레드에서 예상치 못한 오류가 발생한 경우<br>
     *     if the batch is interrupted or a worker fails unexpectedly
     */
    public List<String> download() {
        UrlMultiResourceContext context = urlMultiResourceContext;
        if (context == null) {
            return List.of();
        }

        int workerCount = (int) Math.min(workerLimit, (long) context.end - context.start + 1);
        AtomicLong nextNumber = new AtomicLong(context.start);
        Path directory = Path.of(context.downloadPath);
        List<Callable<Map<Integer, String>>> tasks = new ArrayList<>(workerCount);
        for (int i = 0; i < workerCount; i++) {
            tasks.add(() -> downloadRemaining(context, directory, nextNumber));
        }

        ExecutorService worker = Executors.newFixedThreadPool(workerCount);

        try {
            Map<Integer, String> failures = new TreeMap<>();
            for (Future<Map<Integer, String>> result : worker.invokeAll(tasks)) {
                failures.putAll(result.get());
            }
            return new ArrayList<>(failures.values());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw FileOperationInterruptedException.downloadBatch(e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw DownloadException.workerFailed(e.getCause());
        } finally {
            worker.shutdownNow();
        }
    }

    private Map<Integer, String> downloadRemaining(UrlMultiResourceContext context, Path directory,
                                                   AtomicLong nextNumber) {
        Map<Integer, String> failures = new TreeMap<>();
        String suffix = fileSuffix(context);
        while (!Thread.currentThread().isInterrupted()) {
            long number = nextNumber.getAndIncrement();
            if (number > context.end) {
                break;
            }
            String url = resourceUrl(context, (int) number);

            try {
                Path file = directory.resolve(number + suffix);
                new UrlResourceDownloader(file.toString()).downloadOrThrow(url);
            } catch (JavaUtilsException e) {
                failures.put((int) number, url);
                log.warn(JavaUtilsException.message("download.batch.resource.failed", number), e);
            }
        }
        return failures;
    }

    private static String resourceUrl(UrlMultiResourceContext context, int number) {
        String identifier = context.format == null ? Integer.toString(number)
            : String.format(Locale.ROOT, context.format, number);
        return context.beforeUrl + identifier + (context.afterUrl == null ? "" : context.afterUrl);
    }

    private static String fileSuffix(UrlMultiResourceContext context) {
        return context.afterUrl == null ? "" : context.afterUrl.split("[?#]", 2)[0];
    }

    public void mergeCommand(final String extension) {
        try {
            merge(extension);
        } catch (JavaUtilsException e) {
            log.error(e.getMessage(), e);
        }
    }

    /**
     * 조건에 맞는 파일을 output.extension에 이어 붙입니다. 숫자로 된 이름은 숫자순으로 먼저 병합하고,
     * 나머지 이름은 사전순으로 처리합니다.<br>
     * Concatenates matching files into output.extension. Numeric names come
     * first in numeric order, followed by other names in lexicographic order.
     *
     * @throws JavaUtilsException 다운로드 설정이나 확장자가 잘못되었거나 병합에 실패한 경우<br>
     *     if the context or extension is invalid, or merging fails
     */
    public Path merge(final String extension) {
        UrlMultiResourceContext context = urlMultiResourceContext;
        if (context == null) {
            throw FileMergeException.missingContext();
        }
        if (extension == null || !extension.matches("[a-zA-Z0-9_-]+")) {
            throw FileMergeException.invalidExtension();
        }

        String suffix = "." + extension;
        Path directory = Path.of(context.downloadPath);
        Path target = directory.resolve("output" + suffix);
        List<Path> files;

        try (Stream<Path> entries = Files.list(directory)) {
            files = entries
                .filter(path -> Files.isRegularFile(path) && !path.equals(target))
                .filter(path -> path.getFileName().toString().endsWith(suffix))
                .sorted(Comparator.<Path, BigInteger>comparing(path -> fileNumber(path, suffix),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(path -> path.getFileName().toString()))
                .collect(Collectors.toList());
        } catch (IOException | UncheckedIOException | SecurityException e) {
            throw FileMergeException.failed(e);
        }

        if (files.isEmpty()) {
            throw FileMergeException.missingFiles(extension);
        }

        try {
            return StagedFile.write(target, output -> {
                for (Path file : files) {
                    Files.copy(file, output);
                }
                return target;
            });
        } catch (IOException | SecurityException e) {
            throw FileMergeException.failed(e);
        }
    }

    private static BigInteger fileNumber(Path path, String suffix) {
        String name = path.getFileName().toString();
        String stem = name.substring(0, name.length() - suffix.length());
        return NUMBER.matcher(stem).matches() ? new BigInteger(stem) : null;
    }

    /**
     * 번호가 붙은 리소스의 URL 패턴, 범위, 저장 경로를 정의합니다.<br>
     * Defines the URL pattern, number range, and output path for numbered resources.
     */
    @Getter
    @Builder
    public static class UrlMultiResourceContext {

        private final String beforeUrl;
        private final String afterUrl;
        private final String format;
        private final int start;
        private final int end;
        private final String downloadPath;
    }
}
