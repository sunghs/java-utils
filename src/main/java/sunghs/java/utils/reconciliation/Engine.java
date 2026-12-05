package sunghs.java.utils.reconciliation;

import java.io.Serial;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import sunghs.java.utils.exception.ReconciliationExecutionException;
import sunghs.java.utils.reconciliation.datasource.ReconcileCursor;
import sunghs.java.utils.reconciliation.datasource.ReconcileDataSource;
import sunghs.java.utils.reconciliation.result.FieldDifference;
import sunghs.java.utils.reconciliation.result.FieldStatistics;
import sunghs.java.utils.reconciliation.result.ReconcileIssue;
import sunghs.java.utils.reconciliation.result.ReconcileResult;
import sunghs.java.utils.reconciliation.result.ReconcileSummary;
import sunghs.java.utils.reconciliation.result.RecordResult;
import sunghs.java.utils.reconciliation.result.RecordStatus;
import sunghs.java.utils.reconciliation.result.TerminationReason;

/**
 * 한 번의 정합성 검증 실행에서 입력 커서, 키 상태와 통계를 관리합니다.<br>
 * Owns the input cursors, key state, and totals for one reconciliation run.
 */
final class Engine<S, T> {

    private static final Pattern ARRAY_INDEX = Pattern.compile("\\[\\d+\\]");
    private static final int MAX_DUPLICATE_SAMPLE = 1_000;

    private final ReconcileConfig<S, T> config;
    private final FieldEngine<S, T> fieldEngine;
    private final Map<String, FieldCounters> fieldStatistics = new LinkedHashMap<>();
    private final List<RecordResult> records = new ArrayList<>();
    private final InputCounts sourceCounts = new InputCounts();
    private final InputCounts targetCounts = new InputCounts();
    private final Instant startedAt = Instant.now();
    private final long startedNanos = System.nanoTime();
    private final long timeoutNanos;

    private OptionalLong sourceTotal = OptionalLong.empty();
    private OptionalLong targetTotal = OptionalLong.empty();
    private long unionKeys;
    private long sharedKeys;
    private long matched;
    private long modified;
    private long sourceOnly;
    private long targetOnly;
    private long duplicateSkipped;
    private long comparisonError;
    private long invalid;
    private long unkeyedError;
    private long fieldDifferences;
    private long fieldErrors;
    private long skippedRecordDetails;
    private long skippedFieldDetails;
    private long skippedDuplicateDetails;
    private long untrackedFieldObservations;

    Engine(ReconcileConfig<S, T> config) {
        this.config = config;
        this.fieldEngine = new FieldEngine<>(config.fields());
        this.timeoutNanos = timeoutNanos(config.timeout());
    }

    ReconcileResult run() {
        RunStop stop = null;
        try {
            checkpoint();
            try (Input<S> source = new Input<>(config.source(), config.sourceKey(), Side.SOURCE, sourceCounts);
                 Input<T> target = new Input<>(config.target(), config.targetKey(), Side.TARGET, targetCounts)) {
                if (config.strategy() == ReconcileStrategy.SORTED_MERGE) {
                    mergeSorted(source, target);
                } else {
                    indexAndCompare(source, target);
                }
                checkpoint();
            }
        } catch (RunStop e) {
            stop = e;
        }

        ReconcileResult result = result(stop);
        if (stop != null && stop.reason != TerminationReason.CANCELLED && stop.reason != TerminationReason.TIMED_OUT
                && config.errorPolicy() == ErrorPolicy.FAIL_FAST) {
            throw new ReconciliationExecutionException(stop.code, stop.reportedCause(), result);
        }

        return result;
    }

    private void indexAndCompare(Input<S> source, Input<T> target) {
        Map<ReconcileKey, Groups<S, T>> index = new LinkedHashMap<>();
        for (Row<S> row; (row = source.nextValid()) != null;) {
            index.computeIfAbsent(row.key(), ignored -> new Groups<>()).addSource(row);
        }
        for (Row<T> row; (row = target.nextValid()) != null;) {
            index.computeIfAbsent(row.key(), ignored -> new Groups<>()).addTarget(row);
        }

        for (var entry : index.entrySet()) {
            checkpoint();
            Groups<S, T> groups = entry.getValue();
            finishKey(entry.getKey(), groups.source, groups.target);
        }
    }

    private void mergeSorted(Input<S> source, Input<T> target) {
        Group<S> left = source.nextGroup();
        Group<T> right = target.nextGroup();
        while (left != null || right != null) {
            checkpoint();
            int order = left == null ? 1 : right == null ? -1 : compareKeys(left.key, right.key);
            if (order < 0) {
                finishKey(left.key, left, null);
                left = source.nextGroup();
            } else if (order > 0) {
                finishKey(right.key, null, right);
                right = target.nextGroup();
            } else {
                finishKey(left.key, left, right);
                left = source.nextGroup();
                right = target.nextGroup();
            }
        }
    }

    private void finishKey(ReconcileKey key, Group<S> source, Group<T> target) {
        boolean duplicated = duplicate(source) || duplicate(target);
        boolean shared = source != null && target != null;
        boolean skipped = duplicated && (config.duplicatePolicy() == DuplicateKeyPolicy.ERROR
            || config.duplicatePolicy() == DuplicateKeyPolicy.COLLECT);
        PairFields fields = null;
        RecordStatus status;
        if (skipped) {
            status = RecordStatus.DUPLICATE_SKIPPED;
        } else if (!shared) {
            status = source == null ? RecordStatus.TARGET_ONLY : RecordStatus.SOURCE_ONLY;
        } else {
            fields = compareFields(source.representative, target.representative);
            status = fields.issue != null ? RecordStatus.COMPARISON_ERROR
                : fields.differencesCount != 0 ? RecordStatus.MODIFIED : RecordStatus.MATCHED;
        }

        unionKeys++;
        if (shared) {
            sharedKeys++;
        }
        updateCounts(sourceCounts, source);
        updateCounts(targetCounts, target);
        switch (status) {
            case MATCHED -> matched++;
            case MODIFIED -> modified++;
            case SOURCE_ONLY -> sourceOnly++;
            case TARGET_ONLY -> targetOnly++;
            case DUPLICATE_SKIPPED -> duplicateSkipped++;
            case COMPARISON_ERROR -> comparisonError++;
            default -> throw new AssertionError(status);
        }

        if (fields != null) {
            fieldDifferences += fields.differencesCount;
            fieldErrors += fields.errorCount;
            untrackedFieldObservations += fields.untracked;
            fields.statistics.forEach((path, counts) ->
                fieldStatistics.computeIfAbsent(path, ignored -> new FieldCounters()).add(counts));
        }
        List<FieldDifference> differences = fields == null ? List.of() : fields.details;
        ReconcileIssue issue = fields == null ? null : fields.issue;
        if (fields != null && canEmit(status)) {
            skippedFieldDetails += fields.differencesCount + fields.errorCount - differences.size();
        }
        emit(status, () -> record(key, status, source, target, differences, issue));
        if (duplicate(source)) {
            emit(RecordStatus.DUPLICATE_SOURCE,
                () -> record(key, RecordStatus.DUPLICATE_SOURCE, source, null, List.of(), null));
        }
        if (duplicate(target)) {
            emit(RecordStatus.DUPLICATE_TARGET,
                () -> record(key, RecordStatus.DUPLICATE_TARGET, null, target, List.of(), null));
        }

        if (issue != null && config.errorPolicy() == ErrorPolicy.FAIL_FAST) {
            throw stop(TerminationReason.FAIL_FAST, issue.code(), issue.cause());
        }
    }

    private PairFields compareFields(S source, T target) {
        PairFields fields = new PairFields(canBuffer());
        try {
            fieldEngine.compare(source, target, fields::observe, this::checkpoint);
        } catch (RunStop e) {
            throw e;
        } catch (FieldStop e) {
            // The failing field has already been recorded.
        } catch (RuntimeException e) {
            fields.issue = new ReconcileIssue("reconcile.compare.failed", e);
        }

        return fields;
    }

    private boolean duplicate(Group<?> group) {
        return group != null && group.size > 1;
    }

    private void updateCounts(InputCounts counts, Group<?> group) {
        if (group == null) {
            return;
        }
        counts.uniqueKeys++;
        if (duplicate(group)) {
            counts.duplicateKeys++;
            counts.extraRows += group.size - 1;
        }
    }

    private int compareKeys(ReconcileKey left, ReconcileKey right) {
        try {
            int order = config.keyComparator().compare(left, right);
            if ((order == 0) != left.equals(right)) {
                throw stop(TerminationReason.ORDER_VIOLATION, "reconcile.order.invalid", null);
            }
            return order;
        } catch (RunStop e) {
            throw e;
        } catch (RuntimeException e) {
            throw stop(TerminationReason.ORDER_VIOLATION, "reconcile.order.invalid", e);
        }
    }

    private void emit(RecordStatus status, Supplier<RecordResult> detail) {
        if (config.resultMode() == ResultMode.SUMMARY_ONLY
                || config.resultMode() == ResultMode.DIFFERENCES_ONLY && status == RecordStatus.MATCHED) {
            return;
        }
        if (config.resultMode() == ResultMode.STREAMING) {
            RecordResult value = detail.get();
            try {
                config.resultSink().accept(value);
            } catch (RuntimeException e) {
                throw stop(TerminationReason.CALLBACK_ERROR, "reconcile.callback.failed", e);
            }
        } else if (canBuffer()) {
            records.add(detail.get());
        } else {
            skippedRecordDetails++;
        }
    }

    private boolean canEmit(RecordStatus status) {
        return canBuffer() && (config.resultMode() != ResultMode.DIFFERENCES_ONLY || status != RecordStatus.MATCHED);
    }

    private boolean canBuffer() {
        return config.resultMode() == ResultMode.STREAMING
            || config.resultMode() != ResultMode.SUMMARY_ONLY && records.size() < config.maxRecordDetails();
    }

    private RecordResult record(ReconcileKey key, RecordStatus status, Group<S> source, Group<T> target,
                                List<FieldDifference> differences, ReconcileIssue issue) {
        boolean duplicateDiagnostic = status == RecordStatus.DUPLICATE_SOURCE || status == RecordStatus.DUPLICATE_TARGET;
        List<Long> sourcePositions = positions(source, duplicateDiagnostic);
        List<Long> targetPositions = positions(target, duplicateDiagnostic);
        if (duplicateDiagnostic) {
            skippedDuplicateDetails += count(source) + count(target) - sourcePositions.size() - targetPositions.size();
        }
        return new RecordResult(key, status, count(source), count(target), sourcePositions, targetPositions,
            retained(source), retained(target), rawGroup(source, duplicateDiagnostic), rawGroup(target, duplicateDiagnostic),
            differences, issue);
    }

    private Object retained(Group<?> group) {
        return config.retainRecords() && group != null ? group.representative : null;
    }

    private long count(Group<?> group) {
        return group == null ? 0 : group.size;
    }

    private List<Long> positions(Group<?> group, boolean duplicateDiagnostic) {
        if (group == null) {
            return List.of();
        }
        if (duplicateDiagnostic && group.positions != null) {
            return group.positions;
        }
        return List.of(group.representativePosition);
    }

    private List<?> rawGroup(Group<?> group, boolean duplicateDiagnostic) {
        return duplicateDiagnostic && group != null && group.rawRows != null ? group.rawRows : List.of();
    }

    private void emitInvalid(Side side, long position, Object row, ReconcileIssue issue) {
        RecordStatus status;
        if (issue == null) {
            invalid++;
            status = RecordStatus.INVALID_KEY;
            issue = new ReconcileIssue("reconcile.key.invalid", null);
        } else {
            unkeyedError++;
            status = RecordStatus.COMPARISON_ERROR;
        }
        ReconcileIssue resultIssue = issue;
        emit(status, () -> new RecordResult(null, status, side == Side.SOURCE ? 1 : 0, side == Side.TARGET ? 1 : 0,
            side == Side.SOURCE ? List.of(position) : List.of(), side == Side.TARGET ? List.of(position) : List.of(),
            side == Side.SOURCE && config.retainRecords() ? row : null,
            side == Side.TARGET && config.retainRecords() ? row : null,
            List.of(), List.of(), List.of(), resultIssue));

        if (status == RecordStatus.COMPARISON_ERROR && config.errorPolicy() == ErrorPolicy.FAIL_FAST) {
            throw stop(TerminationReason.FAIL_FAST, issue.code(), issue.cause());
        }
    }

    private void progress() {
        if (config.progressListener() == null
                || (sourceCounts.rows + targetCounts.rows) % config.progressInterval() != 0) {
            return;
        }
        try {
            config.progressListener().accept(new ReconcileProgress(sourceCounts.rows, targetCounts.rows,
                sourceTotal, targetTotal));
        } catch (RuntimeException e) {
            throw stop(TerminationReason.CALLBACK_ERROR, "reconcile.callback.failed", e);
        }
    }

    private void checkpoint() {
        if (Thread.currentThread().isInterrupted()) {
            throw stop(TerminationReason.CANCELLED, "reconcile.cancelled", null);
        }
        boolean cancelled;
        try {
            cancelled = config.cancelled().getAsBoolean();
        } catch (RuntimeException e) {
            throw stop(TerminationReason.CALLBACK_ERROR, "reconcile.callback.failed", e);
        }
        if (cancelled) {
            throw stop(TerminationReason.CANCELLED, "reconcile.cancelled", null);
        }
        if (timeoutNanos != Long.MAX_VALUE && System.nanoTime() - startedNanos >= timeoutNanos) {
            throw stop(TerminationReason.TIMED_OUT, "reconcile.timeout", null);
        }
    }

    private static long timeoutNanos(Duration timeout) {
        if (timeout == null) {
            return Long.MAX_VALUE;
        }
        try {
            return timeout.toNanos();
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    private ReconcileResult result(RunStop stop) {
        Instant finished = Instant.now();
        TerminationReason reason = stop == null ? TerminationReason.COMPLETED : stop.reason;
        long terminalErrors = stop == null ? 0
            : stop.getSuppressed().length + (reason == TerminationReason.CANCELLED
                || reason == TerminationReason.TIMED_OUT || reason == TerminationReason.FAIL_FAST ? 0 : 1);
        ReconcileSummary summary = new ReconcileSummary(sourceCounts.rows, targetCounts.rows,
            sourceCounts.validRows, targetCounts.validRows, sourceCounts.uniqueKeys, targetCounts.uniqueKeys,
            unionKeys, sharedKeys, matched, modified, sourceOnly, targetOnly, duplicateSkipped, comparisonError,
            sourceCounts.duplicateKeys, targetCounts.duplicateKeys, sourceCounts.extraRows + targetCounts.extraRows,
            invalid, unkeyedError, terminalErrors, fieldDifferences, fieldErrors, skippedRecordDetails,
            skippedFieldDetails, untrackedFieldObservations, skippedDuplicateDetails, startedAt, finished,
            Duration.ofNanos(System.nanoTime() - startedNanos), reason);
        Map<String, FieldStatistics> stats = new LinkedHashMap<>();
        fieldStatistics.forEach((path, counts) -> stats.put(path, counts.snapshot()));
        ReconcileIssue issue = stop == null ? null : new ReconcileIssue(stop.code, stop.reportedCause());
        return new ReconcileResult(summary, records, stats, issue);
    }

    private Object capture(String path, Object value) {
        return switch (config.valueCapture()) {
            case NONE -> null;
            case ORIGINAL -> value;
            case DISPLAY -> {
                try {
                    yield value == null ? null : config.masker().apply(path, value);
                } catch (RuntimeException e) {
                    throw stop(TerminationReason.CALLBACK_ERROR, "reconcile.callback.failed", e);
                }
            }
        };
    }

    private static RunStop stop(TerminationReason reason, String code, Throwable cause) {
        if (cause instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            if (reason != TerminationReason.RESOURCE_CLOSE_ERROR) {
                return new RunStop(TerminationReason.CANCELLED, "reconcile.cancelled", cause);
            }
        }
        return new RunStop(reason, code, cause);
    }

    private enum Side {
        SOURCE("source"),
        TARGET("target");

        private final String property;

        Side(String property) {
            this.property = property;
        }
    }

    private final class Input<R> implements AutoCloseable {

        private final ReconcileCursor<R> cursor;
        private final Function<? super R, ReconcileKey> keyExtractor;
        private final Side side;
        private final InputCounts counts;
        private Row<R> lookAhead;
        private ReconcileKey previous;
        private boolean exhausted;

        private Input(ReconcileDataSource<R> source, Function<? super R, ReconcileKey> keyExtractor,
                      Side side, InputCounts counts) {
            this.keyExtractor = keyExtractor;
            this.side = side;
            this.counts = counts;
            try {
                if (config.progressListener() != null) {
                    OptionalLong size = source.size();
                    if (side == Side.SOURCE) {
                        sourceTotal = size;
                    } else {
                        targetTotal = size;
                    }
                }
                this.cursor = Objects.requireNonNull(source.open());
            } catch (Exception e) {
                throw stop(TerminationReason.SOURCE_ERROR, code("open"), e);
            }
        }

        private Row<R> nextValid() {
            while (!exhausted) {
                checkpoint();
                R value;
                try {
                    if (!cursor.hasNext()) {
                        exhausted = true;
                        return null;
                    }
                    value = cursor.next();
                } catch (Exception e) {
                    throw stop(TerminationReason.SOURCE_ERROR, code("read"), e);
                }
                long position = ++counts.rows;
                ReconcileKey key;
                try {
                    key = value == null ? null : keyExtractor.apply(value);
                } catch (RuntimeException e) {
                    progress();
                    emitInvalid(side, position, value, new ReconcileIssue("reconcile.key.extract", e));
                    continue;
                }
                if (key == null) {
                    progress();
                    emitInvalid(side, position, value, null);
                    continue;
                }

                counts.validRows++;
                progress();
                if (config.strategy() == ReconcileStrategy.SORTED_MERGE) {
                    if (previous != null && compareKeys(previous, key) > 0) {
                        throw stop(TerminationReason.ORDER_VIOLATION, "reconcile.order.invalid", null);
                    }
                    previous = key;
                }
                return new Row<>(key, value, position);
            }
            return null;
        }

        private Group<R> nextGroup() {
            Row<R> row = lookAhead == null ? nextValid() : lookAhead;
            if (row == null) {
                return null;
            }

            Group<R> group = new Group<>(row);
            lookAhead = nextValid();
            while (lookAhead != null && row.key().equals(lookAhead.key())) {
                group.add(lookAhead);
                lookAhead = nextValid();
            }
            return group;
        }

        @Override
        public void close() {
            try {
                cursor.close();
            } catch (Exception e) {
                throw stop(TerminationReason.RESOURCE_CLOSE_ERROR, code("close"), e);
            }
        }

        private String code(String operation) {
            return "reconcile." + side.property + "." + operation;
        }
    }

    private record Row<R>(ReconcileKey key, R value, long position) {
    }

    private final class Groups<L, R> {
        private Group<L> source;
        private Group<R> target;

        private void addSource(Row<L> row) {
            if (source == null) {
                source = new Group<>(row);
            } else {
                source.add(row);
            }
        }

        private void addTarget(Row<R> row) {
            if (target == null) {
                target = new Group<>(row);
            } else {
                target.add(row);
            }
        }
    }

    private final class Group<R> {

        private final ReconcileKey key;
        private R representative;
        private long representativePosition;
        private long size = 1;
        private List<Long> positions;
        private List<R> rawRows;

        private Group(Row<R> row) {
            this.key = row.key();
            this.representative = row.value();
            this.representativePosition = row.position();
        }

        private void add(Row<R> row) {
            size++;
            if (canBuffer()) {
                if (positions == null) {
                    positions = new ArrayList<>();
                    positions.add(representativePosition);
                    if (config.duplicatePolicy() == DuplicateKeyPolicy.COLLECT && config.retainRecords()) {
                        rawRows = new ArrayList<>();
                        rawRows.add(representative);
                    }
                }
                if (positions.size() < MAX_DUPLICATE_SAMPLE) {
                    positions.add(row.position());
                    if (rawRows != null) {
                        rawRows.add(row.value());
                    }
                }
            }
            if (config.duplicatePolicy() == DuplicateKeyPolicy.KEEP_LAST) {
                representative = row.value();
                representativePosition = row.position();
            }
        }
    }

    private static final class InputCounts {
        private long rows;
        private long validRows;
        private long uniqueKeys;
        private long duplicateKeys;
        private long extraRows;
    }

    private static final class FieldCounters {
        private long matches;
        private long mismatches;
        private long errors;

        private void add(FieldCounters other) {
            matches += other.matches;
            mismatches += other.mismatches;
            errors += other.errors;
        }

        private FieldStatistics snapshot() {
            return new FieldStatistics(matches + mismatches, matches, mismatches, errors);
        }
    }

    private final class PairFields {

        private final Map<String, FieldCounters> statistics = new LinkedHashMap<>();
        private final List<FieldDifference> details = new ArrayList<>();
        private final boolean collect;
        private long differencesCount;
        private long errorCount;
        private long untracked;
        private int newPaths;
        private ReconcileIssue issue;

        private PairFields(boolean collect) {
            this.collect = collect;
        }

        private void observe(FieldEngine.Observation observation) {
            String logical = observation.path();
            String path = logical.indexOf('[') < 0 ? logical : ARRAY_INDEX.matcher(logical).replaceAll("[]");
            FieldCounters counters = statistics.get(path);
            if (counters == null) {
                boolean seen = fieldStatistics.containsKey(path);
                if (seen || (long) fieldStatistics.size() + newPaths < config.maxFieldStatistics()) {
                    counters = new FieldCounters();
                    statistics.put(path, counters);
                    if (!seen) {
                        newPaths++;
                    }
                } else {
                    untracked++;
                }
            }

            if (observation.type() == null) {
                if (counters != null) {
                    counters.matches++;
                }
                return;
            }

            ReconcileIssue fieldIssue = null;
            if (observation.error()) {
                errorCount++;
                if (counters != null) {
                    counters.errors++;
                }
                fieldIssue = new ReconcileIssue("reconcile.field.error", observation.cause());
                if (issue == null) {
                    issue = fieldIssue;
                }
            } else {
                differencesCount++;
                if (counters != null) {
                    counters.mismatches++;
                }
            }

            if (collect && details.size() < config.maxFieldDetails()) {
                details.add(new FieldDifference(logical, observation.sourcePath(), observation.targetPath(),
                    capture(logical, observation.sourceValue()), capture(logical, observation.targetValue()),
                    observation.type(), fieldIssue));
            }
            if (fieldIssue != null && config.errorPolicy() == ErrorPolicy.FAIL_FAST) {
                throw new FieldStop();
            }
        }
    }

    private static final class FieldStop extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        private FieldStop() {
            super(null, null, false, false);
        }
    }

    private static final class RunStop extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        private final TerminationReason reason;
        private final String code;

        private RunStop(TerminationReason reason, String code, Throwable cause) {
            super(code, cause, true, false);
            this.reason = reason;
            this.code = code;
        }

        private Throwable reportedCause() {
            return getSuppressed().length == 0 ? getCause() : this;
        }
    }
}
