package sunghs.java.utils.reconciliation;

/**
 * 원본을 변경하지 않고 두 값을 비교합니다.<br>
 * Compares two values without mutating the inputs.
 */
@FunctionalInterface
public interface ValueComparator<S, T> {
    boolean matches(S source, T target);
}
