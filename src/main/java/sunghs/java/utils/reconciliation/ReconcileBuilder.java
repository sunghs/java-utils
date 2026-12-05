package sunghs.java.utils.reconciliation;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import sunghs.java.utils.exception.InvalidReconciliationConfigurationException;
import sunghs.java.utils.reconciliation.datasource.ReconcileDataSource;
import sunghs.java.utils.reconciliation.result.ReconcileResult;
import sunghs.java.utils.reconciliation.result.RecordResult;

/**
 * 독립적인 입력 타입으로 정합성 검증을 설정합니다. 빌더는 한 스레드에서 사용합니다.<br>
 * Configures independently typed inputs. Use a builder from one thread.
 *
 * @param <S> Source 행 타입<br>Source row type
 * @param <T> Target 행 타입<br>Target row type
 */
public final class ReconcileBuilder<S, T> {

    private final ReconcileDataSource<S> source;
    private final ReconcileDataSource<T> target;
    private List<Function<? super S, ?>> sourceKeys = List.of();
    private List<Function<? super T, ?>> targetKeys = List.of();
    private UnaryOperator<Object> keyNormalizer = UnaryOperator.identity();
    private Comparator<ReconcileKey> keyComparator = ReconcileKey.naturalOrder();
    private final Map<String, FieldEngine.Mapping<S, T>> mappings = new LinkedHashMap<>();
    private final Set<String> includes = new LinkedHashSet<>();
    private final Set<String> ignores = new LinkedHashSet<>();
    private final Map<String, ValueComparator<?, ?>> policies = new LinkedHashMap<>();
    private final Map<String, List<Function<?, ?>>> normalizers = new LinkedHashMap<>();
    private final Map<String, String> collectionKeys = new LinkedHashMap<>();
    private ValueComparator<?, ?> defaultPolicy;
    private int maxDepth = 32;
    private DuplicateKeyPolicy duplicatePolicy = DuplicateKeyPolicy.ERROR;
    private ErrorPolicy errorPolicy = ErrorPolicy.COLLECT_AND_CONTINUE;
    private ReconcileStrategy strategy = ReconcileStrategy.HASH_INDEX;
    private ResultMode resultMode = ResultMode.DIFFERENCES_ONLY;
    private int maxRecordDetails = 10_000;
    private int maxFieldDetails = 100;
    private int maxFieldStatistics = 10_000;
    private ValueCapture valueCapture = ValueCapture.NONE;
    private BiFunction<String, Object, String> masker = (path, value) -> "[redacted]";
    private boolean retainRecords;
    private Consumer<RecordResult> resultSink;
    private Consumer<ReconcileProgress> progressListener;
    private long progressInterval = 1_000;
    private BooleanSupplier cancelled = () -> false;
    private Duration timeout;

    ReconcileBuilder(ReconcileDataSource<S> source, ReconcileDataSource<T> target) {
        this.source = required(source, "source");
        this.target = required(target, "target");
    }

    public ReconcileBuilder<S, T> key(String path) {
        return keys(path);
    }

    public ReconcileBuilder<S, T> keys(String... paths) {
        required(paths, "key paths");
        List<String> shared = Arrays.asList(paths.clone());
        return keyPaths(shared, shared);
    }

    public ReconcileBuilder<S, T> keyMapping(String sourcePath, String targetPath) {
        return keyPaths(List.of(path(sourcePath)), List.of(path(targetPath)));
    }

    public ReconcileBuilder<S, T> keyPaths(List<String> sourcePaths, List<String> targetPaths) {
        required(sourcePaths, "source key paths");
        required(targetPaths, "target key paths");
        if (sourcePaths.isEmpty() || sourcePaths.size() != targetPaths.size()) {
            throw invalid("key paths must be nonempty and have the same arity");
        }

        List<Function<? super S, ?>> left = new ArrayList<>();
        List<Function<? super T, ?>> right = new ArrayList<>();
        for (int i = 0; i < sourcePaths.size(); i++) {
            String sourcePath = path(sourcePaths.get(i));
            String targetPath = path(targetPaths.get(i));
            left.add(row -> FieldEngine.readKeyPath(row, sourcePath));
            right.add(row -> FieldEngine.readKeyPath(row, targetPath));
        }

        sourceKeys = List.copyOf(left);
        targetKeys = List.copyOf(right);
        return this;
    }

    public ReconcileBuilder<S, T> key(Function<? super S, ?> sourceKey, Function<? super T, ?> targetKey) {
        return keyFunctions(List.of(required(sourceKey, "source key")), List.of(required(targetKey, "target key")));
    }

    public ReconcileBuilder<S, T> keyFunctions(List<? extends Function<? super S, ?>> sourceFunctions,
                                               List<? extends Function<? super T, ?>> targetFunctions) {
        required(sourceFunctions, "source key functions");
        required(targetFunctions, "target key functions");
        if (sourceFunctions.isEmpty() || sourceFunctions.size() != targetFunctions.size()) {
            throw invalid("key functions must be nonempty and have the same arity");
        }

        sourceFunctions.forEach(function -> required(function, "source key function"));
        targetFunctions.forEach(function -> required(function, "target key function"));
        sourceKeys = List.copyOf(sourceFunctions);
        targetKeys = List.copyOf(targetFunctions);
        return this;
    }

    /**
     * 누락되지 않은 구성요소를 양쪽에서 같은 방식으로 정규화합니다.<br>
     * Normalizes each present key component with the same function on both sides.
     *
     * @param normalizer 원본 값을 수정하지 않는 함수<br>function that does not mutate its input
     * @return 이 빌더<br>this builder
     */
    public ReconcileBuilder<S, T> normalizeKey(UnaryOperator<Object> normalizer) {
        this.keyNormalizer = required(normalizer, "key normalizer");
        return this;
    }

    /**
     * 정렬 병합에 사용할 키의 전순서를 지정합니다. 0은 키의 equals와 일치해야 합니다.<br>
     * Sets the total ordering for sorted merge. A zero comparison must agree with key equality.
     *
     * @param comparator 양쪽 입력을 정렬하는 데 사용한 비교자<br>the comparator used to sort both inputs
     * @return 이 빌더<br>this builder
     */
    public ReconcileBuilder<S, T> keyComparator(Comparator<ReconcileKey> comparator) {
        this.keyComparator = required(comparator, "key comparator");
        return this;
    }

    public ReconcileBuilder<S, T> fieldMapping(String sourcePath, String targetPath) {
        return fieldMapping(targetPath, sourcePath, targetPath);
    }

    public ReconcileBuilder<S, T> fieldMapping(String name, String sourcePath, String targetPath) {
        return addMapping(new FieldEngine.Mapping<>(path(name), path(sourcePath), path(targetPath), null, null));
    }

    public ReconcileBuilder<S, T> fieldMapping(String name, Function<? super S, ?> sourceField,
                                               Function<? super T, ?> targetField) {
        return addMapping(new FieldEngine.Mapping<>(path(name), null, null,
            required(sourceField, "source field"), required(targetField, "target field")));
    }

    private ReconcileBuilder<S, T> addMapping(FieldEngine.Mapping<S, T> mapping) {
        if (mappings.putIfAbsent(mapping.name(), mapping) != null) {
            throw invalid("duplicate field mapping");
        }
        return this;
    }

    public ReconcileBuilder<S, T> include(String... paths) {
        addPaths(includes, paths);
        return this;
    }

    public ReconcileBuilder<S, T> ignore(String... paths) {
        addPaths(ignores, paths);
        return this;
    }

    public ReconcileBuilder<S, T> defaultPolicy(ValueComparator<?, ?> policy) {
        this.defaultPolicy = required(policy, "default policy");
        return this;
    }

    public ReconcileBuilder<S, T> policy(String field, ValueComparator<?, ?> policy) {
        policies.put(path(field), required(policy, "field policy"));
        return this;
    }

    public <V, R> ReconcileBuilder<S, T> normalizer(String field, Function<? super V, ? extends R> normalizer) {
        normalizers.computeIfAbsent(path(field), ignored -> new ArrayList<>())
            .add(required(normalizer, "field normalizer"));
        return this;
    }

    public ReconcileBuilder<S, T> collectionKey(String field, String keyPath) {
        collectionKeys.put(path(field), path(keyPath));
        return this;
    }

    public ReconcileBuilder<S, T> maxDepth(int depth) {
        if (depth < 1 || depth > 256) {
            throw invalid("maxDepth must be between 1 and 256");
        }
        this.maxDepth = depth;
        return this;
    }

    public ReconcileBuilder<S, T> duplicateKeyPolicy(DuplicateKeyPolicy policy) {
        this.duplicatePolicy = required(policy, "duplicate policy");
        return this;
    }

    public ReconcileBuilder<S, T> errorPolicy(ErrorPolicy policy) {
        this.errorPolicy = required(policy, "error policy");
        return this;
    }

    public ReconcileBuilder<S, T> strategy(ReconcileStrategy strategy) {
        this.strategy = required(strategy, "strategy");
        return this;
    }

    public ReconcileBuilder<S, T> resultMode(ResultMode mode) {
        this.resultMode = required(mode, "result mode");
        return this;
    }

    public ReconcileBuilder<S, T> maxRecordDetails(int max) {
        this.maxRecordDetails = limit(max, "record detail limit");
        return this;
    }

    public ReconcileBuilder<S, T> maxFieldDetails(int max) {
        this.maxFieldDetails = limit(max, "field detail limit");
        return this;
    }

    public ReconcileBuilder<S, T> maxFieldStatistics(int max) {
        this.maxFieldStatistics = limit(max, "field statistics limit");
        return this;
    }

    public ReconcileBuilder<S, T> valueCapture(ValueCapture capture) {
        this.valueCapture = required(capture, "value capture");
        return this;
    }

    public ReconcileBuilder<S, T> masker(BiFunction<String, Object, String> masker) {
        this.masker = required(masker, "masker");
        return this;
    }

    public ReconcileBuilder<S, T> retainRecords(boolean retain) {
        this.retainRecords = retain;
        return this;
    }

    /**
     * 스트리밍 모드에서 호출 스레드가 동기적으로 전달할 결과 소비자를 설정합니다.<br>
     * Sets the consumer called synchronously on the caller thread in streaming mode.
     *
     * @param sink 확정된 결과를 받는 함수<br>function receiving finalized results
     * @return 이 빌더<br>this builder
     */
    public ReconcileBuilder<S, T> resultSink(Consumer<RecordResult> sink) {
        this.resultSink = required(sink, "result sink");
        return this;
    }

    public ReconcileBuilder<S, T> onProgress(long interval, Consumer<ReconcileProgress> listener) {
        if (interval <= 0) {
            throw invalid("progress interval must be positive");
        }
        this.progressListener = required(listener, "progress listener");
        this.progressInterval = interval;
        return this;
    }

    public ReconcileBuilder<S, T> cancellation(BooleanSupplier cancelled) {
        this.cancelled = required(cancelled, "cancellation signal");
        return this;
    }

    public ReconcileBuilder<S, T> timeout(Duration timeout) {
        required(timeout, "timeout");
        if (timeout.isZero() || timeout.isNegative()) {
            throw invalid("timeout must be positive");
        }

        this.timeout = timeout;
        return this;
    }

    /**
     * 소스를 열기 전에 설정을 검증하고 현재 설정의 스냅샷을 생성합니다.<br>
     * Validates settings before opening inputs and captures an immutable configuration snapshot.
     *
     * @return 실행 가능한 정합성 검증기<br>the configured reconciler
     * @throws InvalidReconciliationConfigurationException 설정이 유효하지 않은 경우<br>if configuration is invalid
     */
    public Reconciler<S, T> build() {
        if (sourceKeys.isEmpty()) {
            throw invalid("a key is required");
        }
        if (resultMode == ResultMode.STREAMING && resultSink == null) {
            throw invalid("STREAMING requires a result sink");
        }

        if (!mappings.isEmpty()) {
            includes.forEach(field -> validateMappedPath(field, true));
            ignores.forEach(field -> validateMappedPath(field, true));
            policies.keySet().forEach(field -> validateMappedPath(field, false));
            normalizers.keySet().forEach(field -> validateMappedPath(field, false));
            collectionKeys.keySet().forEach(field -> validateMappedPath(field, false));
        }

        Map<String, List<Function<?, ?>>> transforms = new LinkedHashMap<>();
        normalizers.forEach((name, values) -> transforms.put(name, List.copyOf(values)));
        FieldEngine.Plan<S, T> plan = new FieldEngine.Plan<>(List.copyOf(mappings.values()), Set.copyOf(includes),
            Set.copyOf(ignores), defaultPolicy, Map.copyOf(policies), Map.copyOf(transforms),
            Map.copyOf(collectionKeys), maxDepth);

        return new Reconciler<>(new ReconcileConfig<>(source, target, extractor(sourceKeys, keyNormalizer),
            extractor(targetKeys, keyNormalizer), keyComparator, plan, duplicatePolicy, errorPolicy, strategy,
            resultMode, maxRecordDetails, maxFieldDetails, maxFieldStatistics, valueCapture, masker, retainRecords,
            resultSink, progressListener, progressInterval, cancelled, timeout));
    }

    public ReconcileResult compare() {
        return build().compare();
    }

    private void validateMappedPath(String field, boolean ancestorAllowed) {
        boolean mapped = mappings.keySet().stream()
            .anyMatch(name -> atOrBelow(field, name) || ancestorAllowed && atOrBelow(name, field));
        if (!mapped) {
            throw invalid("a configured logical field is outside the explicit mappings");
        }
    }

    private static boolean atOrBelow(String field, String parent) {
        return field.equals(parent) || field.startsWith(parent + ".") || field.startsWith(parent + "[");
    }

    private static <R> Function<R, ReconcileKey> extractor(List<Function<? super R, ?>> functions,
                                                           UnaryOperator<Object> normalizer) {
        return row -> {
            if (row == null) {
                return null;
            }
            List<Object> components = new ArrayList<>(functions.size());
            for (Function<? super R, ?> function : functions) {
                Object input = function.apply(row);
                if (input == null) {
                    return null;
                }

                Object value = normalizer.apply(input);
                if (!ReconcileKey.valid(value)) {
                    return null;
                }
                components.add(value);
            }
            return new ReconcileKey(components);
        };
    }

    private static String path(String path) {
        try {
            FieldEngine.validatePath(required(path, "field path"));
            return path;
        } catch (IllegalArgumentException e) {
            throw new InvalidReconciliationConfigurationException("reconciliation.configuration.invalid", e,
                "invalid field path");
        }
    }

    private static void addPaths(Set<String> destination, String[] paths) {
        required(paths, "field paths");
        List<String> validated = Arrays.stream(paths)
            .map(ReconcileBuilder::path)
            .toList();
        destination.addAll(validated);
    }

    private static int limit(int max, String name) {
        if (max < 0) {
            throw invalid(name + " must be nonnegative");
        }
        return max;
    }

    private static <V> V required(V value, String name) {
        if (value == null) {
            throw invalid(name + " is required");
        }
        return value;
    }

    private static InvalidReconciliationConfigurationException invalid(String reason) {
        return new InvalidReconciliationConfigurationException("reconciliation.configuration.invalid", null, reason);
    }
}
