package sunghs.java.utils.reconciliation;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * 정합성 검증에 사용하는 기본 비교 정책입니다.<br>
 * Supplies built-in comparison policies for reconciliation.
 */
public final class ComparisonPolicies {

    private ComparisonPolicies() {
    }

    /**
     * 스칼라의 타입과 동등성을 엄격히 비교합니다.<br>
     * Compares scalar types and equality strictly.
     */
    public static ValueComparator<Object, Object> exact() {
        return Exact.INSTANCE;
    }

    public static ValueComparator<Object, Object> ignoreCase() {
        return text(String::equalsIgnoreCase);
    }

    public static ValueComparator<Object, Object> trim() {
        return text((left, right) -> left.strip().equals(right.strip()));
    }

    public static ValueComparator<Object, Object> ignoreAllWhitespace() {
        return text((left, right) -> withoutWhitespace(left).equals(withoutWhitespace(right)));
    }

    public static ValueComparator<Object, Object> nullOrEmpty() {
        return (left, right) -> Exact.INSTANCE.matches(left, right)
            || ((left == null || "".equals(left)) && (right == null || "".equals(right)));
    }

    public static ValueComparator<Object, Object> absoluteTolerance(BigDecimal tolerance) {
        requireNonnegative(tolerance);
        return nullable((left, right) -> decimal(left).subtract(decimal(right)).abs().compareTo(tolerance) <= 0);
    }

    /**
     * Source 절댓값에 대한 상대 오차를 비교합니다. 1은 1%를 나타냅니다.<br>
     * Compares relative error against the absolute source value. A value of 1 means 1%.
     */
    public static ValueComparator<Object, Object> percentageTolerance(BigDecimal percent) {
        requireNonnegative(percent);
        return relativeTolerance(percent.movePointLeft(2));
    }

    /**
     * Source 절댓값에 대한 상대 오차를 비교합니다. 0.01은 1%를 나타냅니다.<br>
     * Compares relative error against the absolute source value. A value of 0.01 means 1%.
     */
    public static ValueComparator<Object, Object> relativeTolerance(BigDecimal fraction) {
        requireNonnegative(fraction);
        return nullable((left, right) -> {
            BigDecimal source = decimal(left);
            BigDecimal limit = source.abs().multiply(fraction);
            return source.subtract(decimal(right)).abs().compareTo(limit) <= 0;
        });
    }

    public static ValueComparator<Object, Object> dateTolerance(Duration tolerance) {
        Objects.requireNonNull(tolerance, "tolerance");
        if (tolerance.isNegative()) {
            throw new IllegalArgumentException("Tolerance must be nonnegative");
        }

        return nullable((left, right) -> distance(left, right).compareTo(tolerance) <= 0);
    }

    public static ValueComparator<Object, Object> sameInstant() {
        return nullable((left, right) -> instant(left).equals(instant(right)));
    }

    public static ValueComparator<Object, Object> sameDate(ZoneId zone) {
        Objects.requireNonNull(zone, "zone");
        return nullable((left, right) -> date(left, zone).equals(date(right, zone)));
    }

    public static ValueComparator<Object, Object> instantPrecision(ChronoUnit unit) {
        if (unit != ChronoUnit.SECONDS && unit != ChronoUnit.MILLIS && unit != ChronoUnit.NANOS) {
            throw new IllegalArgumentException("Precision must be seconds, milliseconds, or nanoseconds");
        }

        return nullable((left, right) -> instant(left).truncatedTo(unit).equals(instant(right).truncatedTo(unit)));
    }

    /**
     * 로컬 날짜나 시간을 지정한 시간대로 변환합니다. 중복 또는 결손 시각은 거부합니다.<br>
     * Converts local dates or date-times in the supplied zone and rejects overlaps and gaps.
     */
    public static Function<Object, Instant> atZone(ZoneId zone) {
        Objects.requireNonNull(zone, "zone");
        return value -> {
            LocalDateTime local;
            if (value instanceof LocalDate day) {
                local = day.atStartOfDay();
            } else if (value instanceof LocalDateTime timestamp) {
                local = timestamp;
            } else {
                return instant(value);
            }

            var offsets = zone.getRules().getValidOffsets(local);
            if (offsets.size() != 1) {
                throw new IllegalArgumentException("Local time has no unique offset");
            }
            return local.toInstant(offsets.getFirst());
        };
    }

    public static ValueComparator<Object, Object> collectionOrdered() {
        return CollectionOrder.ORDERED;
    }

    public static ValueComparator<Object, Object> collectionUnordered() {
        return CollectionOrder.UNORDERED;
    }

    private static ValueComparator<Object, Object> text(BiPredicate<String, String> policy) {
        return nullable((left, right) -> policy.test((String) left, (String) right));
    }

    private static ValueComparator<Object, Object> nullable(BiPredicate<Object, Object> policy) {
        return (left, right) -> left == null || right == null ? left == right : policy.test(left, right);
    }

    private static String withoutWhitespace(String value) {
        var result = new StringBuilder(value.length());
        value.codePoints()
            .filter(point -> !Character.isWhitespace(point) && !Character.isSpaceChar(point))
            .forEach(result::appendCodePoint);
        return result.toString();
    }

    private static void requireNonnegative(BigDecimal value) {
        Objects.requireNonNull(value, "tolerance");
        if (value.signum() < 0) {
            throw new IllegalArgumentException("Tolerance must be nonnegative");
        }
    }

    private static BigDecimal decimal(Object value) {
        return switch (value) {
            case BigDecimal number -> number;
            case BigInteger number -> new BigDecimal(number);
            case Byte number -> BigDecimal.valueOf(number.longValue());
            case Short number -> BigDecimal.valueOf(number.longValue());
            case Integer number -> BigDecimal.valueOf(number.longValue());
            case Long number -> BigDecimal.valueOf(number);
            case Float number when Float.isFinite(number) -> new BigDecimal(Float.toString(number));
            case Double number when Double.isFinite(number) -> BigDecimal.valueOf(number);
            case null, default -> throw new IllegalArgumentException("A finite supported number is required");
        };
    }

    private static Duration distance(Object left, Object right) {
        Object source = localType(left);
        Object target = localType(right);
        if (source instanceof LocalDate day && target instanceof LocalDate other) {
            return Duration.ofDays(ChronoUnit.DAYS.between(day, other)).abs();
        }
        if (source instanceof LocalTime time && target instanceof LocalTime other) {
            return Duration.between(time, other).abs();
        }
        if (source instanceof LocalDateTime timestamp && target instanceof LocalDateTime other) {
            return Duration.between(timestamp, other).abs();
        }
        return Duration.between(instant(source), instant(target)).abs();
    }

    private static Object localType(Object value) {
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        if (value instanceof java.sql.Time time) {
            return time.toLocalTime();
        }
        return value;
    }

    private static Instant instant(Object value) {
        return switch (value) {
            case Instant timestamp -> timestamp;
            case OffsetDateTime timestamp -> timestamp.toInstant();
            case ZonedDateTime timestamp -> timestamp.toInstant();
            case java.sql.Timestamp timestamp -> timestamp.toInstant();
            case Date timestamp when !(timestamp instanceof java.sql.Date || timestamp instanceof java.sql.Time) ->
                Instant.ofEpochMilli(timestamp.getTime());
            case null, default -> throw new IllegalArgumentException("An instant or explicit time-zone conversion is required");
        };
    }

    private static LocalDate date(Object value, ZoneId zone) {
        return switch (localType(value)) {
            case LocalDate day -> day;
            case LocalDateTime timestamp -> timestamp.toLocalDate();
            case null, default -> instant(value).atZone(zone).toLocalDate();
        };
    }

    enum Exact implements ValueComparator<Object, Object> {
        INSTANCE;

        @Override
        public boolean matches(Object left, Object right) {
            return left == right || (left != null && right != null
                && left.getClass() == right.getClass() && Objects.deepEquals(left, right));
        }
    }

    enum CollectionOrder implements ValueComparator<Object, Object> {
        ORDERED,
        UNORDERED;

        @Override
        public boolean matches(Object left, Object right) {
            return FieldEngine.collectionMatches(left, right, this);
        }
    }
}
