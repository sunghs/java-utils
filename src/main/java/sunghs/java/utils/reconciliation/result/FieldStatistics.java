package sunghs.java.utils.reconciliation.result;

/**
 * 같은 논리 필드 경로의 평가 결과를 집계합니다.<br>
 * Counts observations of one logical field path.
 *
 * @param comparedCount 성공적으로 평가한 비교 수<br>Number of comparisons evaluated successfully
 * @param matchedCount 일치한 비교 수<br>Number of matching comparisons
 * @param mismatchCount 불일치한 비교 수<br>Number of mismatching comparisons
 * @param errorCount 필드 평가 오류 수<br>Number of field evaluation errors
 */
public record FieldStatistics(long comparedCount, long matchedCount, long mismatchCount, long errorCount) {
}
