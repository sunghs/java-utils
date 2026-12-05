package sunghs.java.utils.reconciliation;

import java.util.function.Function;
import sunghs.java.utils.exception.InvalidReconciliationConfigurationException;
import sunghs.java.utils.reconciliation.datasource.ReconcileDataSource;
import sunghs.java.utils.reconciliation.result.ReconcileResult;

/**
 * 검증 설정을 보관하고 호출마다 독립적으로 실행합니다.<br>
 * Holds a reconciliation configuration and creates independent state for each run.
 *
 * @param <S> Source 행 타입<br>Source row type
 * @param <T> Target 행 타입<br>Target row type
 */
public final class Reconciler<S, T> {

    private final ReconcileConfig<S, T> config;

    Reconciler(ReconcileConfig<S, T> config) {
        this.config = config;
    }

    public static <S, T> ReconcileBuilder<S, T> builder(Iterable<? extends S> source, Iterable<? extends T> target) {
        if (source == null || target == null) {
            throw new InvalidReconciliationConfigurationException("reconciliation.configuration.invalid", null,
                "source and target are required");
        }
        return builder(ReconcileDataSource.fromIterable(source), ReconcileDataSource.fromIterable(target));
    }

    public static <S, T> ReconcileBuilder<S, T> builder(ReconcileDataSource<S> source, ReconcileDataSource<T> target) {
        return new ReconcileBuilder<>(source, target);
    }

    /**
     * 두 입력에 동일한 타입 안전 키 추출기를 사용합니다.<br>
     * Uses one type-safe key extractor for both inputs.
     */
    public static <T> ReconcileBuilder<T, T> builder(Iterable<? extends T> source, Iterable<? extends T> target,
                                                    Function<? super T, ?> key) {
        return Reconciler.<T, T>builder(source, target)
            .key(key, key);
    }

    /**
     * 각 입력에서 커서를 열어 실행하고 종료 시 커서를 닫습니다.<br>
     * Opens a cursor per input and closes the cursors when the run ends.
     *
     * @return 정합성 검증 결과<br>the reconciliation result
     */
    public ReconcileResult compare() {
        return new Engine<>(config).run();
    }
}
