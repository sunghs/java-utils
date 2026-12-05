package sunghs.java.utils.reconciliation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import sunghs.java.utils.reconciliation.result.DifferenceType;

import static sunghs.java.utils.reconciliation.FieldAccess.MISSING;

/**
 * 키가 일치한 두 행의 필드 관측값을 생성합니다.<br>
 * Produces field observations for a pair of rows with matching keys.
 */
final class FieldEngine<S, T> {

    record Plan<S, T>(
        List<Mapping<S, T>> mappings,
        Set<String> includes,
        Set<String> ignores,
        ValueComparator<?, ?> defaultPolicy,
        Map<String, ValueComparator<?, ?>> policies,
        Map<String, List<Function<?, ?>>> normalizers,
        Map<String, String> collectionKeys,
        int maxDepth
    ) {
    }

    record Mapping<S, T>(
        String name,
        String sourcePath,
        String targetPath,
        Function<? super S, ?> source,
        Function<? super T, ?> target
    ) {
    }

    record Observation(
        String path,
        String sourcePath,
        String targetPath,
        Object sourceValue,
        Object targetValue,
        DifferenceType type,
        Throwable cause
    ) {
        boolean error() {
            if (type == null) {
                return false;
            }
            return switch (type) {
                case ACCESS_ERROR, CUSTOM_COMPARISON_ERROR, CYCLE_DETECTED, MAX_DEPTH_EXCEEDED,
                    NO_COMPARABLE_FIELDS, DUPLICATE_COLLECTION_KEY -> true;
                default -> false;
            };
        }
    }

    private final Plan<S, T> plan;
    private final List<String> configuredPaths;

    FieldEngine(Plan<S, T> plan) {
        this.plan = plan;
        var paths = new TreeSet<>(plan.policies().keySet());
        paths.addAll(plan.normalizers().keySet());
        paths.addAll(plan.collectionKeys().keySet());
        configuredPaths = paths.stream().filter(this::selected).toList();
    }

    static void validatePath(String path) {
        FieldAccess.validatePath(path);
    }

    static Object readKeyPath(Object input, String path) {
        Object value = FieldAccess.readPath(input, path);
        return value == MISSING ? null : value;
    }

    static Object readPath(Object input, String path) {
        Object value = FieldAccess.readPath(input, path);
        if (value == MISSING) {
            throw new IllegalArgumentException("Reconciliation field path is missing");
        }
        return value;
    }

    void compare(S source, T target, Consumer<Observation> sink, Runnable checkpoint) {
        Run run = new Run(sink, checkpoint);
        if (!plan.mappings().isEmpty()) {
            for (var mapping : plan.mappings()) {
                Paths paths = new Paths(mapping.name(), pathOrName(mapping.sourcePath(), mapping.name()),
                    pathOrName(mapping.targetPath(), mapping.name()));
                run.readAndVisit(paths, null, 1,
                    () -> extract(source, mapping.sourcePath(), mapping.source()),
                    () -> extract(target, mapping.targetPath(), mapping.target()));
            }
        } else if (!plan.includes().isEmpty()) {
            for (String path : new TreeSet<>(plan.includes())) {
                if (plan.includes().stream().noneMatch(parent -> isDescendant(path, parent))) {
                    run.readAndVisit(Paths.same(path), null, 1,
                        () -> FieldAccess.readPath(source, path), () -> FieldAccess.readPath(target, path));
                }
            }
        } else {
            run.visit(source, target, Paths.same(""), null, 0);
        }

        run.reportUnresolvedPolicies();
        if (run.observations == 0) {
            run.emit(Paths.same(""), null, null, DifferenceType.NO_COMPARABLE_FIELDS, null);
        }
    }

    static boolean collectionMatches(Object left, Object right, ComparisonPolicies.CollectionOrder order) {
        if (left == null || right == null) {
            return left == right;
        }
        if (!FieldAccess.isSequence(left) || !FieldAccess.isSequence(right)) {
            return false;
        }
        var plan = new Plan<>(List.of(), Set.of(), Set.of(), order, Map.of(), Map.of(), Map.of(), 32);
        boolean[] matches = {true};
        new FieldEngine<>(plan).compare(left, right, observation -> matches[0] &= observation.type() == null, () -> { });
        return matches[0];
    }

    private static <V> Object extract(V input, String path, Function<? super V, ?> function) {
        return function == null ? FieldAccess.readPath(input, path) : function.apply(input);
    }

    private static String pathOrName(String path, String name) {
        return path == null ? name : path;
    }

    private static boolean isDescendant(String path, String parent) {
        return path.startsWith(parent + ".") || path.startsWith(parent + "[");
    }

    private boolean selected(String path) {
        if (plan.ignores().stream().anyMatch(ignore -> path.equals(ignore) || isDescendant(path, ignore))) {
            return false;
        }
        return path.isEmpty() || plan.includes().isEmpty() || plan.includes().stream()
            .anyMatch(include -> path.equals(include) || isDescendant(path, include) || isDescendant(include, path));
    }

    private final class Run {

        private final Consumer<Observation> sink;
        private final Runnable checkpoint;
        private final Set<String> unresolvedPolicies = new LinkedHashSet<>(configuredPaths);
        private long observations;

        private Run(Consumer<Observation> sink, Runnable checkpoint) {
            this.sink = sink;
            this.checkpoint = checkpoint;
        }

        private void readAndVisit(Paths paths, Branch ancestors, int depth, Read from, Read to) {
            checkpoint.run();
            if (!selected(paths.logical())) {
                return;
            }
            Object source;
            Object target;
            try {
                source = from.get();
                target = to.get();
            } catch (RuntimeException exception) {
                unresolvedPolicies.remove(paths.logical());
                emit(paths, null, null, DifferenceType.ACCESS_ERROR, exception);
                return;
            }
            visit(source, target, paths, ancestors, depth);
        }

        private void visit(Object source, Object target, Paths paths, Branch ancestors, int depth) {
            checkpoint.run();
            if (!selected(paths.logical())) {
                return;
            }
            unresolvedPolicies.remove(paths.logical());
            if (depth > plan.maxDepth()) {
                emit(paths, source, target, DifferenceType.MAX_DEPTH_EXCEEDED, null);
                return;
            }
            if (source == MISSING || target == MISSING) {
                emit(paths, source, target, DifferenceType.FIELD_MISSING, null);
                return;
            }

            Object left = source;
            Object right = target;
            try {
                for (Function<?, ?> normalizer : plan.normalizers().getOrDefault(paths.logical(), List.of())) {
                    left = normalize(normalizer, left);
                    right = normalize(normalizer, right);
                }
            } catch (RuntimeException exception) {
                emit(paths, source, target, DifferenceType.CUSTOM_COMPARISON_ERROR, exception);
                return;
            }

            ValueComparator<?, ?> policy = plan.policies().get(paths.logical());
            if (policy == null && useDefaultPolicy(left, right)) {
                policy = plan.defaultPolicy();
            }
            boolean customPolicy = policy != null && !(policy instanceof ComparisonPolicies.CollectionOrder
                || policy == ComparisonPolicies.Exact.INSTANCE);
            if (customPolicy && plan.collectionKeys().containsKey(paths.logical())) {
                emit(paths, null, null, DifferenceType.CUSTOM_COMPARISON_ERROR,
                    new IllegalArgumentException("A field cannot use both keyed collection matching and a custom comparator"));
                return;
            }
            if (customPolicy) {
                compareWithPolicy(policy, left, right, source, target, paths);
                return;
            }
            if (left == null || right == null) {
                emit(paths, source, target, left == right ? null : DifferenceType.NULL_MISMATCH, null);
                return;
            }
            if (plan.collectionKeys().containsKey(paths.logical())
                && (!FieldAccess.isSequence(left) || !FieldAccess.isSequence(right))) {
                emit(paths, source, target, DifferenceType.TYPE_MISMATCH, null);
                return;
            }

            for (Branch branch = ancestors; branch != null; branch = branch.parent()) {
                if (branch.source() == left && branch.target() == right) {
                    emit(paths, source, target, DifferenceType.CYCLE_DETECTED, null);
                    return;
                }
            }
            Branch branch = new Branch(left, right, ancestors);

            if (FieldAccess.isSequence(left) && FieldAccess.isSequence(right)) {
                compareSequences(left, right, paths, branch, depth, policy);
            } else if (FieldAccess.isSequence(left) || FieldAccess.isSequence(right)
                || scalar(left) != scalar(right) || policy instanceof ComparisonPolicies.CollectionOrder) {
                emit(paths, source, target, DifferenceType.TYPE_MISMATCH, null);
            } else if (scalar(left)) {
                compareScalars(left, right, source, target, paths);
            } else {
                compareProperties(left, right, paths, branch, depth);
            }
        }

        private void compareScalars(Object left, Object right, Object source, Object target, Paths paths) {
            if (left.getClass() != right.getClass()) {
                emit(paths, source, target, DifferenceType.TYPE_MISMATCH, null);
                return;
            }
            boolean equal;
            try {
                equal = left.equals(right);
            } catch (RuntimeException exception) {
                emit(paths, source, target, DifferenceType.CUSTOM_COMPARISON_ERROR, exception);
                return;
            }
            emit(paths, source, target, equal ? null : DifferenceType.VALUE_MISMATCH, null);
        }

        private void compareWithPolicy(ValueComparator<?, ?> policy, Object left, Object right,
                                       Object source, Object target, Paths paths) {
            boolean matched;
            try {
                matched = matches(policy, left, right);
            } catch (RuntimeException exception) {
                emit(paths, source, target, DifferenceType.CUSTOM_COMPARISON_ERROR, exception);
                return;
            }
            DifferenceType difference = left == null ^ right == null
                ? DifferenceType.NULL_MISMATCH : DifferenceType.VALUE_MISMATCH;
            emit(paths, source, target, matched ? null : difference, null);
        }

        private void compareProperties(Object left, Object right, Paths paths, Branch branch, int depth) {
            Set<String> names;
            try {
                names = FieldAccess.names(left);
                names.addAll(FieldAccess.names(right));
            } catch (RuntimeException exception) {
                emit(paths, left, right, DifferenceType.ACCESS_ERROR, exception);
                return;
            }

            if (names.isEmpty()) {
                boolean emptyStructures = (left instanceof Map<?, ?> || left.getClass().isRecord())
                    && (right instanceof Map<?, ?> || right.getClass().isRecord());
                emit(paths, left, right, emptyStructures ? null : DifferenceType.NO_COMPARABLE_FIELDS, null);
                return;
            }
            for (String name : names) {
                readAndVisit(paths.child(name), branch, depth + 1,
                    () -> FieldAccess.readProperty(left, name), () -> FieldAccess.readProperty(right, name));
            }
        }

        private void compareSequences(Object left, Object right, Paths paths, Branch branch, int depth,
                                      ValueComparator<?, ?> policy) {
            List<?> source;
            List<?> target;
            try {
                source = FieldAccess.sequence(left);
                target = FieldAccess.sequence(right);
            } catch (RuntimeException exception) {
                emit(paths, left, right, DifferenceType.ACCESS_ERROR, exception);
                return;
            }
            String key = plan.collectionKeys().get(paths.logical());
            if (key != null) {
                compareKeyed(source, target, key, paths, branch, depth);
                return;
            }
            boolean unordered = policy == ComparisonPolicies.CollectionOrder.UNORDERED
                || policy != ComparisonPolicies.CollectionOrder.ORDERED && left instanceof Set<?> && right instanceof Set<?>;
            if (unordered || policy == ComparisonPolicies.CollectionOrder.ORDERED) {
                if (compareCollectionOrder(source, target, paths, depth, unordered)) {
                    return;
                }
            }
            if (source.size() != target.size()) {
                emit(paths, source.size(), target.size(), DifferenceType.COLLECTION_SIZE_MISMATCH, null);
            } else if (source.isEmpty()) {
                emit(paths, source, target, null, null);
            }

            int paired = Math.min(source.size(), target.size());
            for (int i = 0; i < paired; i++) {
                visit(source.get(i), target.get(i), paths.indices(i, i, i), branch, depth + 1);
            }
            for (int i = paired; i < Math.max(source.size(), target.size()); i++) {
                checkpoint.run();
                Paths element = paths.indices(i, i, i);
                if (selected(element.logical())) {
                    emit(element, i < source.size() ? source.get(i) : MISSING,
                        i < target.size() ? target.get(i) : MISSING,
                        DifferenceType.COLLECTION_ELEMENT_MISSING, null);
                }
            }
        }

        private boolean compareCollectionOrder(List<?> source, List<?> target, Paths paths, int depth,
                                               boolean unordered) {
            if (hasNestedPolicies(paths.logical())) {
                if (!unordered) {
                    return false;
                }
                unresolvedPolicies.removeIf(child -> paths.logical().isEmpty() || isDescendant(child, paths.logical()));
                emit(paths, null, null, DifferenceType.CUSTOM_COMPARISON_ERROR,
                    new IllegalArgumentException("Unordered collections require a policy at the collection boundary"));
                return true;
            }
            if (unordered && source.size() != target.size()) {
                emit(paths, source.size(), target.size(), DifferenceType.COLLECTION_SIZE_MISMATCH, null);
                return true;
            }
            if (!unordered && source.size() != target.size()) {
                return false;
            }

            List<Object> left = snapshot(source, paths, depth);
            if (left == null) {
                return true;
            }
            List<Object> right = snapshot(target, paths, depth);
            if (right == null) {
                return true;
            }

            if (unordered) {
                DifferenceType difference = bag(left).equals(bag(right)) ? null : DifferenceType.COLLECTION_ELEMENT_MISSING;
                emit(paths, source, target, difference, null);
                return true;
            }
            if (!left.equals(right) && bag(left).equals(bag(right))) {
                emit(paths, source, target, DifferenceType.COLLECTION_ORDER_MISMATCH, null);
                return true;
            }
            return false;
        }

        private List<Object> snapshot(List<?> values, Paths paths, int depth) {
            var result = new ArrayList<>();
            for (int index = 0; index < values.size(); index++) {
                String path = paths.logical() + "[" + index + "]";
                if (!selected(path)) {
                    continue;
                }
                try {
                    result.add(canonical(values.get(index), path, new IdentityHashMap<>(), depth + 1));
                } catch (TraversalException exception) {
                    emit(paths, null, null, exception.type, exception.getCause());
                    return null;
                }
            }
            return result;
        }

        private Object canonical(Object value, String path, IdentityHashMap<Object, Boolean> active, int depth) {
            checkpoint.run();
            if (depth > plan.maxDepth()) {
                throw new TraversalException(DifferenceType.MAX_DEPTH_EXCEEDED, null);
            }
            if (value == null || scalar(value)) {
                return value == null ? null : new Scalar(value.getClass(), value);
            }
            if (active.put(value, Boolean.TRUE) != null) {
                throw new TraversalException(DifferenceType.CYCLE_DETECTED, null);
            }
            try {
                if (FieldAccess.isSequence(value)) {
                    var items = new ArrayList<>();
                    var sequence = FieldAccess.sequence(value);
                    for (int index = 0; index < sequence.size(); index++) {
                        String childPath = path + "[" + index + "]";
                        if (selected(childPath)) {
                            items.add(canonical(sequence.get(index), childPath, active, depth + 1));
                        }
                    }
                    return value instanceof Set<?> ? new Unordered(bag(items)) : items;
                }

                var properties = new HashMap<String, Object>();
                Set<String> names;
                try {
                    names = FieldAccess.names(value);
                } catch (RuntimeException exception) {
                    throw new TraversalException(DifferenceType.ACCESS_ERROR, exception);
                }
                if (names.isEmpty() && !(value instanceof Map<?, ?> || value.getClass().isRecord())) {
                    throw new TraversalException(DifferenceType.NO_COMPARABLE_FIELDS, null);
                }
                for (String name : names) {
                    String childPath = FieldAccess.childPath(path, name);
                    if (!selected(childPath)) {
                        continue;
                    }
                    Object child;
                    try {
                        child = FieldAccess.readProperty(value, name);
                    } catch (RuntimeException exception) {
                        throw new TraversalException(DifferenceType.ACCESS_ERROR, exception);
                    }
                    properties.put(name, canonical(child, childPath, active, depth + 1));
                }
                return properties;
            } finally {
                active.remove(value);
            }
        }

        private void compareKeyed(List<?> left, List<?> right, String key, Paths paths, Branch branch, int depth) {
            Map<Scalar, Element> source = elements(left, key, paths);
            Map<Scalar, Element> target = elements(right, key, paths);
            if (source == null || target == null) {
                return;
            }
            Set<Scalar> keys = new LinkedHashSet<>(source.keySet());
            keys.addAll(target.keySet());
            if (keys.isEmpty()) {
                emit(paths, left, right, null, null);
            }
            for (Scalar id : keys) {
                checkpoint.run();
                Element from = source.get(id);
                Element to = target.get(id);
                int index = from == null ? to.index() : from.index();
                Paths element = paths.indices(index, from == null ? index : from.index(),
                    to == null ? index : to.index());
                if (from == null || to == null) {
                    if (selected(element.logical())) {
                        emit(element, from == null ? MISSING : from.value(), to == null ? MISSING : to.value(),
                            DifferenceType.COLLECTION_ELEMENT_MISSING, null);
                    }
                } else {
                    visit(from.value(), to.value(), element, branch, depth + 1);
                }
            }
        }

        private Map<Scalar, Element> elements(List<?> items, String key, Paths paths) {
            var result = new LinkedHashMap<Scalar, Element>();
            for (int i = 0; i < items.size(); i++) {
                checkpoint.run();
                Object item = items.get(i);
                Object id;
                try {
                    id = readKeyPath(item, key);
                } catch (RuntimeException exception) {
                    emit(paths, null, null, DifferenceType.ACCESS_ERROR, exception);
                    return null;
                }
                if (!ReconcileKey.valid(id)) {
                    emit(paths, null, null, DifferenceType.ACCESS_ERROR, null);
                    return null;
                }
                if (result.putIfAbsent(new Scalar(id.getClass(), id), new Element(i, item)) != null) {
                    emit(paths, null, null, DifferenceType.DUPLICATE_COLLECTION_KEY, null);
                    return null;
                }
            }
            return result;
        }

        private void emit(Paths paths, Object source, Object target, DifferenceType type, Throwable cause) {
            sink.accept(new Observation(paths.logical(), source == MISSING ? null : paths.source(),
                target == MISSING ? null : paths.target(),
                source == MISSING ? null : source, target == MISSING ? null : target, type, cause));
            observations++;
        }

        private void reportUnresolvedPolicies() {
            for (String path : unresolvedPolicies) {
                checkpoint.run();
                emit(Paths.same(path), MISSING, MISSING, DifferenceType.FIELD_MISSING, null);
            }
        }
    }

    private boolean hasNestedPolicies(String path) {
        return java.util.stream.Stream.of(plan.policies().keySet(), plan.normalizers().keySet(),
            plan.collectionKeys().keySet())
            .flatMap(Set::stream)
            .anyMatch(child -> path.isEmpty() || isDescendant(child, path));
    }

    private static Map<Object, Integer> bag(List<Object> values) {
        var counts = new HashMap<Object, Integer>();
        for (Object value : values) {
            counts.merge(value, 1, Integer::sum);
        }
        return counts;
    }

    private static boolean scalar(Object value) {
        return value != MISSING && !(value instanceof Map<?, ?>) && !FieldAccess.isSequence(value)
            && FieldAccess.isScalar(value);
    }

    private boolean useDefaultPolicy(Object left, Object right) {
        if (plan.defaultPolicy() instanceof ComparisonPolicies.CollectionOrder) {
            return FieldAccess.isSequence(left) && FieldAccess.isSequence(right);
        }
        return left == null || right == null || scalar(left) && scalar(right);
    }

    @SuppressWarnings("unchecked")
    private static Object normalize(Function<?, ?> normalizer, Object value) {
        return ((Function<Object, ?>) normalizer).apply(value);
    }

    @SuppressWarnings("unchecked")
    private static boolean matches(ValueComparator<?, ?> policy, Object source, Object target) {
        return ((ValueComparator<Object, Object>) policy).matches(source, target);
    }

    private record Paths(String logical, String source, String target) {
        static Paths same(String path) {
            return new Paths(path, path, path);
        }

        Paths child(String name) {
            return new Paths(FieldAccess.childPath(logical, name), FieldAccess.childPath(source, name),
                FieldAccess.childPath(target, name));
        }

        Paths indices(int index, int left, int right) {
            return new Paths(logical + "[" + index + "]", source + "[" + left + "]", target + "[" + right + "]");
        }
    }

    private record Branch(Object source, Object target, Branch parent) {
    }

    private record Scalar(Class<?> type, Object value) {
    }

    private record Unordered(Map<Object, Integer> values) {
    }

    private record Element(int index, Object value) {
    }

    private static final class TraversalException extends RuntimeException {

        @java.io.Serial
        private static final long serialVersionUID = 1L;

        private final DifferenceType type;

        private TraversalException(DifferenceType type, Throwable cause) {
            super(null, cause, false, false);
            this.type = type;
        }
    }

    @FunctionalInterface
    private interface Read {
        Object get();
    }
}
