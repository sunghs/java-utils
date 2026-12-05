package sunghs.java.utils.reconciliation.result;

/**
 * 한 필드의 차이와 설정상 보관하도록 선택한 값을 담습니다.<br>
 * Holds a field difference and any values enabled by the capture policy.
 *
 * @param fieldPath 논리 필드 경로<br>Logical field path
 * @param sourcePath Source 필드 경로 또는 {@code null}<br>Source field path or {@code null}
 * @param targetPath Target 필드 경로 또는 {@code null}<br>Target field path or {@code null}
 * @param sourceValue Source 상세 값 또는 {@code null}<br>Captured source value or {@code null}
 * @param targetValue Target 상세 값 또는 {@code null}<br>Captured target value or {@code null}
 * @param type 차이 유형<br>Difference type
 * @param issue 선택적인 평가 오류<br>Optional evaluation issue
 */
public record FieldDifference(String fieldPath, String sourcePath, String targetPath,
                              Object sourceValue, Object targetValue, DifferenceType type,
                              ReconcileIssue issue) {

    @Override
    public String toString() {
        return "FieldDifference[type=" + type + "]";
    }
}
