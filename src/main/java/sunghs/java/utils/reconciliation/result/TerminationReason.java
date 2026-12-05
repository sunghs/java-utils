package sunghs.java.utils.reconciliation.result;

/**
 * 비교 실행을 종료한 이유입니다.<br>
 * Describes why a reconciliation run ended.
 */
public enum TerminationReason {
    COMPLETED,
    CANCELLED,
    TIMED_OUT,
    SOURCE_ERROR,
    ORDER_VIOLATION,
    CALLBACK_ERROR,
    RESOURCE_CLOSE_ERROR,
    FAIL_FAST
}
