package sunghs.java.utils.reconciliation.result;

/**
 * 필드의 불일치 또는 평가 실패 원인을 나타냅니다.<br>
 * Identifies a field mismatch or evaluation failure.
 */
public enum DifferenceType {
    VALUE_MISMATCH,
    TYPE_MISMATCH,
    NULL_MISMATCH,
    FIELD_MISSING,
    COLLECTION_SIZE_MISMATCH,
    COLLECTION_ELEMENT_MISSING,
    COLLECTION_ORDER_MISMATCH,
    ACCESS_ERROR,
    CUSTOM_COMPARISON_ERROR,
    CYCLE_DETECTED,
    MAX_DEPTH_EXCEEDED,
    NO_COMPARABLE_FIELDS,
    DUPLICATE_COLLECTION_KEY
}
