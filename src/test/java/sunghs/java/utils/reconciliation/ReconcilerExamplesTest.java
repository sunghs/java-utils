package sunghs.java.utils.reconciliation;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.InvalidReconciliationConfigurationException;
import sunghs.java.utils.exception.ReconciliationExecutionException;
import sunghs.java.utils.reconciliation.datasource.ReconcileDataSource;
import sunghs.java.utils.reconciliation.result.DifferenceType;
import sunghs.java.utils.reconciliation.result.TerminationReason;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 사용자 문서의 공개 API 예제를 컴파일하고 실행합니다.<br>
 * Compiles and runs the public API examples in the user guide.
 */
class ReconcilerExamplesTest {

    record LegacyUser(long id, String fullName, BigDecimal amount, Instant transactionTime) {
    }

    record NewUser(long memberId, String name, BigDecimal balance, Instant paidAt) {
    }

    @Test
    void comparesMapRows() {
        var source = List.of(Map.of("id", 1, "email", "old@example.com"));
        var target = List.of(Map.of("id", 1, "email", "new@example.com"));

        var result = Reconciler.builder(source, target)
            .key("id")
            .include("email")
            .compare();

        assertEquals(1, result.getSummary().modifiedCount());
        assertEquals(DifferenceType.VALUE_MISMATCH,
            result.getModifiedRecords().getFirst().differences().getFirst().type());
    }

    @Test
    void mapsRecordsOfDifferentTypesAndAppliesPolicies() {
        var time = Instant.parse("2026-12-04T00:00:00Z");
        var source = List.of(new LegacyUser(7, " Kim ", new BigDecimal("10.00"), time));
        var target = List.of(new NewUser(7, "Kim", new BigDecimal("10.01"), time.plusSeconds(2)));

        var result = Reconciler.builder(source, target)
            .key(LegacyUser::id, NewUser::memberId)
            .fieldMapping("name", LegacyUser::fullName, NewUser::name)
            .fieldMapping("balance", "amount", "balance")
            .fieldMapping("time", "transactionTime", "paidAt")
            .normalizer("name", String::strip)
            .policy("balance", ComparisonPolicies.absoluteTolerance(new BigDecimal("0.01")))
            .policy("time", ComparisonPolicies.dateTolerance(Duration.ofSeconds(5)))
            .compare();

        assertTrue(result.isFullyMatched());
    }

    @Test
    void usesOneTypedExtractorAndSnapshotsBuilderOptions() {
        var time = Instant.EPOCH;
        var first = new LegacyUser(7, "Kim", BigDecimal.ONE, time);
        var second = new LegacyUser(7, "KIM", BigDecimal.ONE, time);
        var builder = Reconciler.builder(List.of(first), List.of(second), LegacyUser::id)
            .fieldMapping("name", LegacyUser::fullName, LegacyUser::fullName);
        var strict = builder.build();

        assertTrue(builder.policy("name", (String left, String right) -> left.equalsIgnoreCase(right))
            .compare().isFullyMatched());
        assertEquals(1, strict.compare().getSummary().modifiedCount());
    }

    @Test
    void rejectsInvalidPlansBeforeOpeningInputs() {
        var source = List.of(Map.of("id", 1));
        assertThrows(InvalidReconciliationConfigurationException.class,
            () -> Reconciler.builder(source, source).compare());
        assertThrows(InvalidReconciliationConfigurationException.class,
            () -> Reconciler.builder(source, source).key("a[-1]"));
        assertThrows(InvalidReconciliationConfigurationException.class,
            () -> Reconciler.builder(source, source).key("id").resultMode(ResultMode.STREAMING).build());
        assertThrows(InvalidReconciliationConfigurationException.class, () -> Reconciler.builder(source, source)
            .key("id")
            .fieldMapping("id", "id")
            .policy("typo", ComparisonPolicies.ignoreCase())
            .build());
    }

    @Test
    void keepsMissingKeysInvalidEvenWithNormalization() {
        var source = List.of(Map.of("value", "old"));
        var target = List.of(Map.of("id", 1, "value", "new"));

        var summary = Reconciler.builder(source, target)
            .key("id")
            .normalizeKey(ignored -> 1)
            .compare()
            .getSummary();

        assertEquals(1, summary.invalidKeyCount());
        assertEquals(1, summary.targetOnlyCount());
    }

    @Test
    void keepsCompositeComponentsAndNumericKeyTypesDistinct() {
        var source = List.of(Map.of("company", "ab", "person", "c", "amount", 3),
            Map.of("company", "xy", "person", 1, "amount", 3));
        var target = List.of(Map.of("employer", "a", "id", "bc", "total", 3),
            Map.of("employer", "xy", "id", 1L, "total", 3));

        var builder = Reconciler.builder(source, target)
            .keyPaths(List.of("company", "person"), List.of("employer", "id"))
            .fieldMapping("amount", "total");

        var strict = builder.compare().getSummary();
        assertEquals(2, strict.sourceOnlyCount());
        assertEquals(2, strict.targetOnlyCount());
        var normalized = builder.normalizeKey(value -> value instanceof Number number ? number.longValue() : value)
            .compare()
            .getSummary();
        assertEquals(1, normalized.matchedCount());
        assertEquals(1, normalized.sourceOnlyCount());
    }

    @Test
    void sortedKeyOrderingPreservesBigDecimalScale() {
        var rows = List.of(Map.of("id", new BigDecimal("1.0"), "value", "a"),
            Map.of("id", new BigDecimal("1.00"), "value", "b"));

        var result = Reconciler.builder(rows, rows)
            .key("id")
            .strategy(ReconcileStrategy.SORTED_MERGE)
            .compare();

        assertTrue(result.isFullyMatched());
        assertEquals(2, result.getSummary().matchedCount());
    }

    @Test
    void distinguishesKeyFailureFromMissingKeyAndHonorsFailFast() {
        var rows = List.of(Map.of("id", 1), Map.of("id", 2));
        var builder = Reconciler.builder(rows, rows)
            .key(row -> {
                if (row.get("id") == 1) {
                    throw new IllegalStateException("key extraction failed");
                }
                return row.get("id");
            }, row -> row.get("id"));

        var summary = builder.compare().getSummary();
        assertEquals(1, summary.unkeyedErrorCount());
        assertEquals(0, summary.invalidKeyCount());
        var failure = assertThrows(ReconciliationExecutionException.class,
            () -> builder.errorPolicy(ErrorPolicy.FAIL_FAST).compare());
        assertEquals("reconcile.key.extract", failure.getCode());
        assertEquals(1, failure.getPartialResult().getSummary().unkeyedErrorCount());
    }

    @Test
    void reportsOpenAndProgressFailuresWithoutCertifyingCompletion() {
        var rows = List.of(Map.of("id", 1));
        ReconcileDataSource<Map<String, Integer>> unavailable = () -> {
            throw new java.io.IOException("input unavailable");
        };
        var unavailableResult = Reconciler.builder(unavailable, ReconcileDataSource.fromIterable(rows))
            .key("id")
            .compare();
        assertEquals(TerminationReason.SOURCE_ERROR, unavailableResult.getSummary().terminationReason());
        assertEquals("reconcile.source.open", unavailableResult.runIssue().code());

        var progressResult = Reconciler.builder(rows, rows)
            .key("id")
            .onProgress(1, progress -> {
                throw new IllegalStateException("progress listener failed");
            })
            .compare();
        assertEquals(TerminationReason.CALLBACK_ERROR, progressResult.getSummary().terminationReason());
        assertEquals("reconcile.callback.failed", progressResult.runIssue().code());
    }

    @Test
    void preservesFieldFailureInFailFastResult() {
        var rows = List.of(Map.of("id", 1, "number", 15));
        var failure = assertThrows(ReconciliationExecutionException.class, () -> Reconciler.builder(rows, rows)
            .key("id")
            .policy("number", (Integer left, Integer right) -> {
                throw new IllegalStateException("policy failed");
            })
            .errorPolicy(ErrorPolicy.FAIL_FAST)
            .compare());
        assertEquals("reconcile.field.error", failure.getCode());
        assertEquals(1, failure.getPartialResult().getSummary().fieldErrorCount());
    }
}
