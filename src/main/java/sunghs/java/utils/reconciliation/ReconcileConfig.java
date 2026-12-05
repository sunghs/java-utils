package sunghs.java.utils.reconciliation;

import java.time.Duration;
import java.util.Comparator;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import sunghs.java.utils.reconciliation.datasource.ReconcileDataSource;
import sunghs.java.utils.reconciliation.result.RecordResult;

/**
 * 한 실행에 필요한 불변 설정입니다.<br>
 * Immutable settings for an execution.
 */
record ReconcileConfig<S, T>(
    ReconcileDataSource<S> source,
    ReconcileDataSource<T> target,
    Function<S, ReconcileKey> sourceKey,
    Function<T, ReconcileKey> targetKey,
    Comparator<ReconcileKey> keyComparator,
    FieldEngine.Plan<S, T> fields,
    DuplicateKeyPolicy duplicatePolicy,
    ErrorPolicy errorPolicy,
    ReconcileStrategy strategy,
    ResultMode resultMode,
    int maxRecordDetails,
    int maxFieldDetails,
    int maxFieldStatistics,
    ValueCapture valueCapture,
    BiFunction<String, Object, String> masker,
    boolean retainRecords,
    Consumer<RecordResult> resultSink,
    Consumer<ReconcileProgress> progressListener,
    long progressInterval,
    BooleanSupplier cancelled,
    Duration timeout) {
}
