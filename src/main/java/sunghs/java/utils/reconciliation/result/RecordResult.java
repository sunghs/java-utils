package sunghs.java.utils.reconciliation.result;

import java.util.List;
import sunghs.java.utils.reconciliation.ReconcileKey;

/**
 * 키별 결과 또는 개별 입력 행의 진단입니다. 위치는 각 입력에서 1부터 시작합니다.<br>
 * Holds a key outcome or an input diagnostic. Positions are one-based within each input.
 *
 * @param key 유효한 매칭 키 또는 {@code null}<br>Valid matching key or {@code null}
 * @param status 결과 상태<br>Result status
 * @param sourceOccurrences Source에서 해당하는 입력 행 수<br>Number of participating source rows
 * @param targetOccurrences Target에서 해당하는 입력 행 수<br>Number of participating target rows
 * @param sourcePositions 보관한 Source 행 위치<br>Retained source row positions
 * @param targetPositions 보관한 Target 행 위치<br>Retained target row positions
 * @param sourceRecord 선택적으로 보관한 Source 대표 행<br>Optional retained source representative
 * @param targetRecord 선택적으로 보관한 Target 대표 행<br>Optional retained target representative
 * @param sourceGroupRecords 수집 정책에서 보관한 Source 중복 행<br>Source duplicate rows retained under the collect policy
 * @param targetGroupRecords 수집 정책에서 보관한 Target 중복 행<br>Target duplicate rows retained under the collect policy
 * @param differences 보관한 필드 차이<br>Retained field differences
 * @param issue 선택적인 오류 진단<br>Optional issue diagnostic
 */
public record RecordResult(ReconcileKey key, RecordStatus status,
                           long sourceOccurrences, long targetOccurrences,
                           List<Long> sourcePositions, List<Long> targetPositions,
                           Object sourceRecord, Object targetRecord,
                           List<?> sourceGroupRecords, List<?> targetGroupRecords,
                           List<FieldDifference> differences, ReconcileIssue issue) {

    public RecordResult {
        sourcePositions = List.copyOf(sourcePositions);
        targetPositions = List.copyOf(targetPositions);
        sourceGroupRecords = List.copyOf(sourceGroupRecords);
        targetGroupRecords = List.copyOf(targetGroupRecords);
        differences = List.copyOf(differences);
    }

    @Override
    public String toString() {
        return "RecordResult[status=" + status + ", sourceOccurrences=" + sourceOccurrences
            + ", targetOccurrences=" + targetOccurrences + ", differences=" + differences.size() + "]";
    }
}
