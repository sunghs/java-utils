package sunghs.java.utils.reconciliation;

/**
 * 중복 키에서 대표 행을 선택하는 정책입니다.<br>
 * Selects whether a duplicate key has a representative row.
 */
public enum DuplicateKeyPolicy {
    ERROR, KEEP_FIRST, KEEP_LAST, COLLECT
}
