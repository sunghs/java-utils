package sunghs.java.utils.reconciliation;

import java.util.OptionalLong;

/**
 * 입력별 처리 건수와 알려진 전체 건수를 전달합니다.<br>
 * Reports observed and, when known, total row counts for each input.
 */
public record ReconcileProgress(long sourceRead, long targetRead,
                                OptionalLong sourceTotal, OptionalLong targetTotal) {
}
