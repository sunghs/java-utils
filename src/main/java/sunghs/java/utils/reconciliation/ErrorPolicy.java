package sunghs.java.utils.reconciliation;

/**
 * 실행 오류가 발생했을 때 중단 여부를 지정합니다.<br>
 * Selects whether execution stops at the first comparison error.
 */
public enum ErrorPolicy {
    FAIL_FAST, COLLECT_AND_CONTINUE
}
