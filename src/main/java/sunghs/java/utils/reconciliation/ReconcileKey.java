package sunghs.java.utils.reconciliation;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import sunghs.java.utils.exception.InvalidReconciliationKeyException;

/**
 * 타입과 구성요소 순서를 보존하는 불변 식별키입니다.<br>
 * An immutable identifier that preserves component types and order.
 */
public record ReconcileKey(List<Object> components) {

    public ReconcileKey {
        if (components == null || components.isEmpty() || components.stream().anyMatch(value -> !valid(value))) {
            throw new InvalidReconciliationKeyException();
        }
        components = List.copyOf(components);
    }

    static boolean valid(Object value) {
        if (value instanceof String string) {
            return !string.codePoints().allMatch(character ->
                Character.isWhitespace(character) || Character.isSpaceChar(character));
        }
        if (value == null) {
            return false;
        }

        Class<?> type = value.getClass();
        return type == Byte.class || type == Short.class || type == Integer.class || type == Long.class
            || type == Float.class || type == Double.class || type == Boolean.class || type == Character.class
            || type == BigInteger.class || type == BigDecimal.class || type == UUID.class
            || type == LocalDate.class || type == LocalTime.class || type == LocalDateTime.class
            || type == Instant.class || type == OffsetDateTime.class || type == ZonedDateTime.class
            || type == Duration.class;
    }

    public static Comparator<ReconcileKey> naturalOrder() {
        return ReconcileKey::compare;
    }

    private static int compare(ReconcileKey first, ReconcileKey second) {
        List<Object> left = first.components;
        List<Object> right = second.components;
        for (int i = 0; i < Math.min(left.size(), right.size()); i++) {
            int difference = compareComponent(left.get(i), right.get(i));
            if (difference != 0) {
                return difference;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    @SuppressWarnings("unchecked")
    private static int compareComponent(Object left, Object right) {
        int type = left.getClass().getName().compareTo(right.getClass().getName());
        if (type != 0) {
            return type;
        }

        int value = ((Comparable<Object>) left).compareTo(right);
        return value == 0 && left instanceof BigDecimal decimal
            ? Integer.compare(decimal.scale(), ((BigDecimal) right).scale()) : value;
    }

    @Override
    public String toString() {
        return "ReconcileKey[components=" + components.size() + "]";
    }
}
