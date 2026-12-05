package sunghs.java.utils.reconciliation.result;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 정합성 검증 실행의 통계와 보관된 상세 결과를 제공합니다.<br>
 * Holds run statistics and any retained reconciliation details.
 *
 * @param summary 전체 요약<br>Run summary
 * @param records 결과 모드에서 보관한 상세 결과<br>Details retained by the result mode
 * @param fieldStatistics 논리 필드별 통계<br>Statistics by logical field path
 * @param runIssue 실행을 중단한 원인 또는 {@code null}<br>Terminal run issue or {@code null}
 */
public record ReconcileResult(ReconcileSummary summary, List<RecordResult> records,
                              Map<String, FieldStatistics> fieldStatistics, ReconcileIssue runIssue) {

    public ReconcileResult {
        records = List.copyOf(records);
        fieldStatistics = Collections.unmodifiableMap(new LinkedHashMap<>(fieldStatistics));
    }

    public ReconcileSummary getSummary() {
        return summary;
    }

    public boolean isFullyMatched() {
        return summary.fullyMatched();
    }

    public List<RecordResult> getMatchedRecords() {
        return byStatus(RecordStatus.MATCHED);
    }

    public List<RecordResult> getModifiedRecords() {
        return byStatus(RecordStatus.MODIFIED);
    }

    public List<RecordResult> getSourceOnlyRecords() {
        return byStatus(RecordStatus.SOURCE_ONLY);
    }

    public List<RecordResult> getTargetOnlyRecords() {
        return byStatus(RecordStatus.TARGET_ONLY);
    }

    public List<RecordResult> getDuplicateRecords() {
        return records.stream()
            .filter(result -> result.status() == RecordStatus.DUPLICATE_SOURCE
                || result.status() == RecordStatus.DUPLICATE_TARGET)
            .toList();
    }

    public List<RecordResult> getErrors() {
        return records.stream()
            .filter(result -> result.status() == RecordStatus.COMPARISON_ERROR
                || result.status() == RecordStatus.INVALID_KEY)
            .toList();
    }

    private List<RecordResult> byStatus(RecordStatus status) {
        return records.stream()
            .filter(result -> result.status() == status)
            .toList();
    }

    @Override
    public String toString() {
        return "ReconcileResult[summary=" + summary + ", records=" + records.size()
            + ", fieldStatistics=" + fieldStatistics.size() + "]";
    }
}
