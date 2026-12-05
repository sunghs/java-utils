package sunghs.java.utils.reconciliation;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import sunghs.java.utils.exception.ReconciliationExecutionException;
import sunghs.java.utils.reconciliation.datasource.ReconcileCursor;
import sunghs.java.utils.reconciliation.datasource.ReconcileDataSource;
import sunghs.java.utils.reconciliation.result.ReconcileResult;
import sunghs.java.utils.reconciliation.result.ReconcileSummary;
import sunghs.java.utils.reconciliation.result.RecordResult;
import sunghs.java.utils.reconciliation.result.RecordStatus;
import sunghs.java.utils.reconciliation.result.TerminationReason;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 키 매칭 알고리즘, 집계와 리소스 종료를 검증합니다.<br>
 * Verifies key matching strategies, counting, and resource cleanup.
 */
class EngineTest {

    /**
     * 정합성 엔진 테스트에서 사용하는 입력 행입니다.<br>
     * Represents an input row used in reconciliation tests.
     */
    public record Row(int id, String value) {
    }

    @ParameterizedTest
    @EnumSource(ReconcileStrategy.class)
    void reportsDirectionCountsDuplicatesAndPreciseRate(ReconcileStrategy strategy) {
        var source = List.of(new Row(1, "same"), new Row(2, "old"), new Row(3, "left"),
            new Row(5, "first"), new Row(5, "second"));
        var target = List.of(new Row(1, "same"), new Row(2, "new"), new Row(4, "right"),
            new Row(5, "first"), new Row(5, "third"));

        var result = compare(source, target, strategy);
        var summary = result.summary();

        assertTrue(summary.complete());
        assertFalse(result.isFullyMatched());
        assertEquals(5, summary.sourceCount());
        assertEquals(4, summary.targetValidKeyCount());
        assertEquals(5, summary.totalComparedKeys());
        assertEquals(1, summary.matchedCount());
        assertEquals(1, summary.modifiedCount());
        assertEquals(1, summary.sourceOnlyCount());
        assertEquals(1, summary.targetOnlyCount());
        assertEquals(1, summary.duplicateSkippedKeyCount());
        assertEquals(1, summary.duplicateSourceKeyCount());
        assertEquals(1, summary.duplicateTargetKeyCount());
        assertEquals(2, summary.duplicateRecordCount());
        assertEquals(2, result.getDuplicateRecords().size());
        assertEquals(0, new BigDecimal("20").compareTo(summary.matchRate().orElseThrow()));
        assertEquals(summary.totalComparedKeys(), keyTotal(summary));
        assertEquals(2, result.fieldStatistics().get("value").comparedCount());
        assertEquals(1, result.fieldStatistics().get("value").mismatchCount());
        assertEquals(1, summary.fieldDifferenceCount());
        assertNull(result.getModifiedRecords().getFirst().differences().getFirst().sourceValue());
    }

    @Test
    void handlesEmptyInputsAndInvalidKeysSeparately() {
        assertTrue(compare(List.of(), List.of(), ReconcileStrategy.HASH_INDEX).isFullyMatched());
        var result = Reconciler.builder(List.of(Map.of("id", " "), Map.of("value", "missing")), List.of())
            .key("id")
            .compare();

        assertEquals(2, result.summary().invalidKeyCount());
        assertEquals(0, result.summary().totalComparedKeys());
        assertTrue(result.summary().matchRate().isEmpty());
        assertFalse(result.isFullyMatched());
        assertEquals(List.of(1L), result.getErrors().getFirst().sourcePositions());
    }

    @Test
    void keepsSelectedDuplicateRepresentativeWithoutCertifyingFullMatch() {
        var source = List.of(new Row(1, "old"), new Row(1, "new"));
        var target = List.of(new Row(1, "new"));
        var kept = Reconciler.builder(source, target)
            .key(Row::id, Row::id)
            .duplicateKeyPolicy(DuplicateKeyPolicy.KEEP_LAST)
            .resultMode(ResultMode.FULL)
            .compare();
        var collected = Reconciler.builder(source, target)
            .key(Row::id, Row::id)
            .duplicateKeyPolicy(DuplicateKeyPolicy.COLLECT)
            .retainRecords(true)
            .compare();

        assertEquals(1, kept.summary().matchedCount());
        assertFalse(kept.isFullyMatched());
        assertEquals(List.of(2L), kept.getMatchedRecords().getFirst().sourcePositions());
        assertEquals(1, collected.summary().duplicateSkippedKeyCount());
        assertEquals(source, collected.getDuplicateRecords().getFirst().sourceGroupRecords());
    }

    @Test
    void truncatesOnlyDetailsAndProtectsValuesAndOriginalRows() {
        var source = List.of(Map.of("id", 1, "a", "person@example.com", "b", "account"));
        var target = List.of(Map.of("id", 1, "a", "target@example.com", "b", "changed"));
        var result = Reconciler.builder(source, target)
            .key("id")
            .maxFieldDetails(1)
            .maxFieldStatistics(1)
            .compare();
        var summaryOnly = Reconciler.builder(source, target)
            .key("id")
            .resultMode(ResultMode.SUMMARY_ONLY)
            .compare();

        assertEquals(2, result.summary().fieldDifferenceCount());
        assertEquals(1, result.summary().skippedFieldDetails());
        assertTrue(result.summary().detailsTruncated());
        assertEquals(1, result.fieldStatistics().size());
        assertTrue(result.summary().untrackedFieldObservations() > 0);
        assertTrue(summaryOnly.records().isEmpty());
        assertEquals(2, summaryOnly.summary().fieldDifferenceCount());
        assertFalse(result.toString().contains("example.com"));
        assertNull(result.records().getFirst().sourceRecord());
        assertThrows(UnsupportedOperationException.class, () -> result.records().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.fieldStatistics().clear());
    }

    @Test
    void reportsMaskedStreamingDetailsAndCountsWithoutRetainingRecords() {
        var delivered = new ArrayList<RecordResult>();
        var result = Reconciler.builder(List.of(new Row(1, "secret")), List.of(new Row(1, "changed")))
            .key(Row::id, Row::id)
            .resultMode(ResultMode.STREAMING)
            .resultSink(delivered::add)
            .valueCapture(ValueCapture.DISPLAY)
            .masker((path, value) -> "***")
            .compare();

        assertEquals(1, delivered.size());
        assertEquals("***", delivered.getFirst().differences().getFirst().sourceValue());
        assertFalse(delivered.toString().contains("secret"));
        assertTrue(result.records().isEmpty());
        assertEquals(1, result.summary().modifiedCount());
    }

    @Test
    void rejectsOrderViolationsAndInconsistentComparator() {
        var unordered = compare(List.of(new Row(2, "b"), new Row(1, "a")),
            List.of(new Row(1, "a")), ReconcileStrategy.SORTED_MERGE);
        var inconsistent = Reconciler.builder(List.of(new Row(1, "a")), List.of(new Row(2, "a")))
            .key(Row::id, Row::id)
            .strategy(ReconcileStrategy.SORTED_MERGE)
            .keyComparator((left, right) -> 0)
            .compare();

        assertEquals(TerminationReason.ORDER_VIOLATION, unordered.summary().terminationReason());
        assertEquals(TerminationReason.ORDER_VIOLATION, inconsistent.summary().terminationReason());
        assertFalse(unordered.summary().complete());
        assertFalse(inconsistent.isFullyMatched());
    }

    @Test
    void boundsDuplicateSamplesInSortedMergeWithoutChangingCounts() {
        var rows = IntStream.range(0, 1_200)
            .mapToObj(index -> new Row(1, Integer.toString(index)))
            .toList();
        var result = Reconciler.builder(rows, List.of(new Row(1, "target")))
            .key(Row::id, Row::id)
            .strategy(ReconcileStrategy.SORTED_MERGE)
            .duplicateKeyPolicy(DuplicateKeyPolicy.COLLECT)
            .retainRecords(true)
            .compare();

        var duplicate = result.getDuplicateRecords().getFirst();
        assertEquals(1_200, duplicate.sourceOccurrences());
        assertEquals(1_000, duplicate.sourcePositions().size());
        assertEquals(1_000, duplicate.sourceGroupRecords().size());
        assertEquals(1_199, result.summary().duplicateRecordCount());
        assertEquals(200, result.summary().skippedDuplicateDetails());
        assertTrue(result.summary().detailsTruncated());
        assertTrue(result.summary().complete());
    }

    @Test
    void stopsAtTimeoutAndDoesNotOpenAnInputAfterExpiry() {
        var opened = new AtomicBoolean();
        ReconcileDataSource<Row> source = () -> {
            opened.set(true);
            throw new AssertionError();
        };

        var result = Reconciler.builder(source, ReconcileDataSource.fromIterable(List.<Row>of()))
            .key(Row::id, Row::id)
            .timeout(Duration.ofNanos(1))
            .compare();

        assertFalse(opened.get());
        assertEquals(TerminationReason.TIMED_OUT, result.summary().terminationReason());
        assertEquals(0, result.summary().errorCount());
        assertTrue(result.summary().matchRate().isEmpty());
    }

    @Test
    void separatesFieldErrorsFromMismatchesAndTerminalFailures() {
        var result = Reconciler.builder(List.of(new Row(1, "a"), new Row(2, "x")),
                List.of(new Row(1, "b"), new Row(2, "x")))
            .key(Row::id, Row::id)
            .policy("value", (String source, String target) -> {
                if ("a".equals(source)) {
                    throw new IllegalStateException("private message");
                }
                return source.equals(target);
            })
            .compare();

        assertTrue(result.summary().complete());
        assertEquals(1, result.summary().comparisonErrorKeyCount());
        assertEquals(1, result.summary().fieldErrorCount());
        assertEquals(1, result.fieldStatistics().get("value").errorCount());
        assertEquals(1, result.summary().matchedCount());
        assertEquals(0, result.summary().modifiedCount());
        assertEquals(2, keyTotal(result.summary()));
        assertFalse(result.toString().contains("private message"));
    }

    @Test
    void closesBothStreamsAfterCooperativeCancellationOrSinkFailure() {
        AtomicInteger closed = new AtomicInteger();
        AtomicBoolean shouldCancel = new AtomicBoolean();
        var source = ReconcileDataSource.fromStream(Stream.of(new Row(1, "a")).onClose(closed::incrementAndGet));
        var target = ReconcileDataSource.fromStream(Stream.of(new Row(1, "a")).onClose(closed::incrementAndGet));

        var cancelled = Reconciler.builder(source, target)
            .key(Row::id, Row::id)
            .onProgress(1, progress -> {
                assertTrue(progress.sourceTotal().isEmpty());
                shouldCancel.set(true);
            })
            .cancellation(shouldCancel::get)
            .compare();

        assertEquals(2, closed.get());
        assertEquals(TerminationReason.CANCELLED, cancelled.summary().terminationReason());

        var sinkFailure = Reconciler.builder(List.of(new Row(1, "a")), List.of(new Row(1, "b")))
            .key(Row::id, Row::id)
            .resultMode(ResultMode.STREAMING)
            .resultSink(record -> { throw new IllegalStateException("private detail"); })
            .compare();
        assertEquals(TerminationReason.CALLBACK_ERROR, sinkFailure.summary().terminationReason());
        assertFalse(sinkFailure.toString().contains("private detail"));
        assertFalse(sinkFailure.runIssue().toString().contains("private detail"));
    }

    @Test
    void preservesPartialRunAndCloseFailureDuringFailFast() {
        var opened = new AtomicInteger();
        ReconcileDataSource<Row> bad = () -> {
            opened.incrementAndGet();
            return new ReconcileCursor<>() {
                @Override
                public boolean hasNext() throws IOException {
                    throw new IOException("read failure");
                }

                @Override
                public Row next() {
                    throw new AssertionError();
                }

                @Override
                public void close() throws IOException {
                    throw new IOException("close failure");
                }
            };
        };

        var failure = assertThrows(ReconciliationExecutionException.class,
            () -> Reconciler.builder(bad, ReconcileDataSource.fromIterable(List.of(new Row(1, "a"))))
                .key(Row::id, Row::id)
                .errorPolicy(ErrorPolicy.FAIL_FAST)
                .compare());

        assertEquals(1, opened.get());
        assertEquals("reconcile.source.read", failure.getCode());
        assertEquals(1, failure.getCause().getSuppressed().length);
        assertEquals(2, failure.getPartialResult().summary().executionErrorCount());
    }

    @Test
    void generatedReorderedDataHasSameKeyStatsAcrossStrategiesAndSourceReversal() {
        var random = new Random(9523);
        var left = new ArrayList<Row>();
        var right = new ArrayList<Row>();
        for (int id = 0; id < 300; id++) {
            if (random.nextBoolean()) left.add(new Row(id, Integer.toString(random.nextInt(4))));
            if (random.nextBoolean()) right.add(new Row(id, Integer.toString(random.nextInt(4))));
        }
        var sorted = compare(left, right, ReconcileStrategy.SORTED_MERGE).summary();
        Collections.shuffle(left, random);
        Collections.shuffle(right, random);
        var hashed = compare(left, right, ReconcileStrategy.HASH_INDEX).summary();
        var reversed = compare(right, left, ReconcileStrategy.HASH_INDEX).summary();

        assertEquals(sorted.totalComparedKeys(), hashed.totalComparedKeys());
        assertEquals(sorted.matchedCount(), hashed.matchedCount());
        assertEquals(sorted.modifiedCount(), hashed.modifiedCount());
        assertEquals(sorted.sourceOnlyCount(), reversed.targetOnlyCount());
        assertEquals(sorted.targetOnlyCount(), reversed.sourceOnlyCount());
        assertEquals(hashed.totalComparedKeys(), keyTotal(hashed));
        assertTrue(sorted.complete());
    }

    private static ReconcileResult compare(List<Row> source, List<Row> target, ReconcileStrategy strategy) {
        return Reconciler.builder(source, target)
            .key(Row::id, Row::id)
            .strategy(strategy)
            .compare();
    }

    private static long keyTotal(ReconcileSummary summary) {
        return summary.matchedCount() + summary.modifiedCount() + summary.sourceOnlyCount() + summary.targetOnlyCount()
            + summary.duplicateSkippedKeyCount() + summary.comparisonErrorKeyCount();
    }
}
