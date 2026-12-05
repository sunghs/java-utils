package sunghs.java.utils.reconciliation.result;

/**
 * 키별 종결 상태 또는 개별 입력 행의 진단 상태입니다.<br>
 * Identifies a terminal key outcome or an input record diagnostic.
 */
public enum RecordStatus {
    MATCHED,
    MODIFIED,
    SOURCE_ONLY,
    TARGET_ONLY,
    DUPLICATE_SOURCE,
    DUPLICATE_TARGET,
    DUPLICATE_SKIPPED,
    INVALID_KEY,
    COMPARISON_ERROR
}
