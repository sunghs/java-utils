package sunghs.java.utils.reconciliation;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.reconciliation.result.DifferenceType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 필드 해석, 중첩 비교, 숫자·시간 정책의 경계를 검증합니다.<br>
 * Verifies field resolution, nested comparison, and numeric and temporal boundaries.
 */
class FieldEngineTest {

    @Test
    void readsBeanRecordInheritedAndIndexedProperties() {
        var legacy = new Legacy("서울");
        var current = new Current(new Address("서울"));
        assertEquals("서울", FieldEngine.readPath(legacy, "label"));
        assertEquals("company", FieldEngine.readPath(legacy, "company"));
        assertEquals("서울", FieldEngine.readPath(current, "address.city"));
        assertEquals(8, FieldEngine.readPath(Map.of("items", new int[]{7, 8}), "items[1]"));
        assertNull(FieldEngine.readKeyPath(Map.of(), "items[1]"));
        assertThrows(IllegalArgumentException.class, () -> FieldEngine.validatePath("items..name"));
        assertThrows(IllegalArgumentException.class, () -> FieldEngine.validatePath("items[2147483648]"));

        var mapping = new FieldEngine.Mapping<Legacy, Current>("city", "label", "address.city", null, null);
        var plan = new FieldEngine.Plan<>(List.of(mapping), Set.of(), Set.of(), null,
            Map.of(), Map.of(), Map.of(), 32);
        var observed = new ArrayList<FieldEngine.Observation>();
        new FieldEngine<>(plan).compare(legacy, current, observed::add, () -> { });
        assertEquals("label", observed.getFirst().sourcePath());
        assertEquals("address.city", observed.getFirst().targetPath());
        assertNull(observed.getFirst().type());
    }

    @Test
    void distinguishesMissingFromNullAndStrictlyChecksScalarTypes() {
        Map<String, Object> left = new HashMap<>();
        left.put("present", null);
        left.put("type", 1);
        var observations = compare(left, Map.of("type", 1L), defaults());
        assertEquals(DifferenceType.FIELD_MISSING, observations.getFirst().type());
        assertEquals("present", observations.getFirst().sourcePath());
        assertNull(observations.getFirst().targetPath());
        assertEquals(DifferenceType.TYPE_MISMATCH, observations.getLast().type());
    }

    @Test
    void appliesIncludesIgnoresAndNormalizationBeforeFieldPolicy() {
        var plan = new FieldEngine.Plan<Object, Object>(List.of(), Set.of("address.city", "updated"),
            Set.of("updated"), ComparisonPolicies.exact(), Map.of("address.city", ComparisonPolicies.ignoreCase()),
            Map.of("address.city", List.of((Function<String, String>) String::strip)), Map.of(), 32);
        var left = Map.of("address", new Address(" Seoul "), "updated", 1);
        var right = Map.of("address", Map.of("city", "seoul"), "updated", 2);

        var observations = compare(left, right, plan);
        assertEquals(1, observations.size());
        assertEquals("address.city", observations.getFirst().path());
        assertNull(observations.getFirst().type());
    }

    @Test
    void reportsConfiguredPathsThatDoNotExist() {
        var plan = new FieldEngine.Plan<Object, Object>(List.of(), Set.of(), Set.of(), null,
            Map.of("address.zip", ComparisonPolicies.exact()), Map.of(), Map.of(), 32);
        var row = Map.of("address", Map.of("city", "Seoul"));
        var observations = compare(row, row, plan);
        assertNull(observations.getFirst().type());
        var missing = observations.getLast();
        assertEquals("address.zip", missing.path());
        assertEquals(DifferenceType.FIELD_MISSING, missing.type());
        assertNull(missing.sourcePath());
        assertNull(missing.targetPath());
    }

    @Test
    void keepsCollectionMultiplicityAndResolvesKeyedElementPaths() {
        var unordered = new FieldEngine.Plan<Object, Object>(List.of(), Set.of(), Set.of(), null,
            Map.of("roles", ComparisonPolicies.collectionUnordered()), Map.of(), Map.of(), 32);
        assertNull(compare(Map.of("roles", List.of("A", "B", "A")),
            Map.of("roles", List.of("B", "A", "A")), unordered).getFirst().type());
        assertEquals(DifferenceType.COLLECTION_ELEMENT_MISSING,
            compare(Map.of("roles", List.of("A", "B", "A")), Map.of("roles", List.of("B", "B", "A")),
                unordered).getFirst().type());
        assertEquals(DifferenceType.COLLECTION_SIZE_MISMATCH,
            compare(Map.of("roles", List.of("A", "B", "A")), Map.of("roles", List.of("B", "A")),
                unordered).getFirst().type());

        var keyed = new FieldEngine.Plan<Object, Object>(List.of(), Set.of(), Set.of(), null,
            Map.of(), Map.of(), Map.of("orders", "id"), 32);
        var left = Map.of("orders", List.of(new Order(1, 30), new Order(2, 10)));
        var right = Map.of("orders", List.of(new Order(2, 10), new Order(1, 40)));
        var change = compare(left, right, keyed).stream()
            .filter(observation -> observation.type() != null)
            .findFirst()
            .orElseThrow();
        assertEquals("orders[0].amount", change.sourcePath());
        assertEquals("orders[1].amount", change.targetPath());
        var duplicates = compare(left, Map.of("orders", List.of(new Order(1, 1), new Order(1, 2))), keyed);
        assertEquals(DifferenceType.DUPLICATE_COLLECTION_KEY, duplicates.getFirst().type());
        assertTrue(duplicates.getFirst().error());
    }

    @Test
    void reportsConflictingCollectionAndComparatorSettings() {
        var plan = new FieldEngine.Plan<Object, Object>(List.of(), Set.of(), Set.of(), null,
            Map.of("orders", (left, right) -> true), Map.of(), Map.of("orders", "id"), 32);
        var row = Map.of("orders", List.of(new Order(1, 30)));
        var result = compare(row, row, plan).getFirst();
        assertEquals(DifferenceType.CUSTOM_COMPARISON_ERROR, result.type());
        assertTrue(result.error());
    }

    @Test
    void handlesCyclesAndDepthWithoutTreatingSharedReferencesAsCycles() {
        Map<String, Object> left = new HashMap<>();
        Map<String, Object> right = new HashMap<>();
        left.put("loop", left);
        right.put("loop", right);
        assertEquals(DifferenceType.CYCLE_DETECTED, compare(left, right, defaults()).getFirst().type());

        var shared = Map.of("value", "same");
        var acyclic = Map.of("first", shared, "second", shared);
        assertTrue(compare(acyclic, acyclic, defaults()).stream().noneMatch(FieldEngine.Observation::error));
        var shallow = new FieldEngine.Plan<Object, Object>(List.of(), Set.of(), Set.of(), null,
            Map.of(), Map.of(), Map.of(), 1);
        assertEquals(DifferenceType.MAX_DEPTH_EXCEEDED, compare(acyclic, acyclic, shallow).getFirst().type());
    }

    @Test
    void reportsGetterAndUserPolicyFailuresAndPropagatesRunControl() {
        var issue = compare(new FailingBean(), Map.of("price", 1), defaults()).getFirst();
        assertEquals(DifferenceType.ACCESS_ERROR, issue.type());
        assertInstanceOf(IllegalStateException.class, issue.cause().getCause());

        var plan = new FieldEngine.Plan<Object, Object>(List.of(), Set.of(), Set.of(), null,
            Map.of("price", (left, right) -> { throw new IllegalStateException("comparator"); }),
            Map.of(), Map.of(), 32);
        var row = Map.of("price", 1);
        var failed = compare(row, row, plan).getFirst();
        assertEquals(DifferenceType.CUSTOM_COMPARISON_ERROR, failed.type());

        var stop = new IllegalStateException();
        var engine = new FieldEngine<>(defaults());
        assertSame(stop, assertThrows(IllegalStateException.class,
            () -> engine.compare(row, row, ignored -> { }, () -> { throw stop; })));
        assertSame(stop, assertThrows(IllegalStateException.class,
            () -> engine.compare(row, row, ignored -> { throw stop; }, () -> { })));
    }

    @Test
    void comparesPreciseNumericAndTextPolicies() {
        var exact = ComparisonPolicies.exact();
        assertFalse(exact.matches(new BigDecimal("1.0"), new BigDecimal("1.00")));
        assertFalse(exact.matches(1, 1L));
        assertTrue(exact.matches(Double.NaN, Double.NaN));
        var absolute = ComparisonPolicies.absoluteTolerance(new BigDecimal("0.01"));
        assertTrue(absolute.matches(new BigInteger("99999999999999999999"), new BigDecimal("99999999999999999999.01")));
        assertTrue(absolute.matches(0.1f, new BigDecimal("0.1")));
        assertFalse(absolute.matches(null, 0));
        assertThrows(IllegalArgumentException.class, () -> absolute.matches(Double.POSITIVE_INFINITY, 0));
        var percent = ComparisonPolicies.percentageTolerance(BigDecimal.ONE);
        assertTrue(percent.matches(-1000L, -1010));
        assertFalse(percent.matches(0, new BigDecimal("0.001")));
        assertTrue(ComparisonPolicies.nullOrEmpty().matches("", null));
        assertFalse(ComparisonPolicies.nullOrEmpty().matches(" ", null));
        assertTrue(ComparisonPolicies.ignoreAllWhitespace().matches("a \tb", "ab"));
    }

    @Test
    void comparesTimeWithExplicitZoneAndPrecision() {
        Instant instant = Instant.parse("2025-01-01T00:00:00Z");
        assertTrue(ComparisonPolicies.sameInstant().matches(instant, OffsetDateTime.parse("2025-01-01T09:00:00+09:00")));
        var tolerance = ComparisonPolicies.dateTolerance(Duration.ofSeconds(5));
        assertTrue(tolerance.matches(instant, instant.plusSeconds(5)));
        assertFalse(tolerance.matches(instant, instant.plusSeconds(5).plusNanos(1)));
        assertThrows(IllegalArgumentException.class, () -> tolerance.matches(instant, LocalDateTime.MIN));
        assertTrue(ComparisonPolicies.instantPrecision(ChronoUnit.SECONDS).matches(instant, instant.plusNanos(999)));
        var eastern = ComparisonPolicies.atZone(ZoneId.of("America/New_York"));
        assertThrows(IllegalArgumentException.class, () -> eastern.apply(LocalDateTime.parse("2025-11-02T01:30")));
    }

    private static List<FieldEngine.Observation> compare(Object left, Object right,
                                                          FieldEngine.Plan<Object, Object> plan) {
        var observations = new ArrayList<FieldEngine.Observation>();
        new FieldEngine<>(plan).compare(left, right, observations::add, () -> { });
        return observations;
    }

    private static FieldEngine.Plan<Object, Object> defaults() {
        return new FieldEngine.Plan<>(List.of(), Set.of(), Set.of(), null, Map.of(), Map.of(), Map.of(), 32);
    }

    public static class Parent {
        public final String company = "company";
    }

    public static class Legacy extends Parent {

        private final String label;

        public Legacy(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public static class FailingBean {
        public int getPrice() {
            throw new IllegalStateException("getter");
        }
    }

    public record Address(String city) {
    }

    public record Current(Address address) {
    }

    public record Order(int id, int amount) {
    }
}
