package sunghs.java.utils.reconciliation.result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * 실행 범위의 통계입니다. 부분 결과의 키 통계는 종결된 키만 포함합니다.<br>
 * Holds run totals. Key totals in partial results include only finalized keys.
 */
public record ReconcileSummary(long sourceCount, long targetCount,
                               long sourceValidRowCount, long targetValidRowCount,
                               long sourceValidKeyCount, long targetValidKeyCount,
                               long totalComparedKeys, long sharedKeyCount,
                               long matchedCount, long modifiedCount,
                               long sourceOnlyCount, long targetOnlyCount,
                               long duplicateSkippedKeyCount, long comparisonErrorKeyCount,
                               long duplicateSourceKeyCount, long duplicateTargetKeyCount,
                               long duplicateRecordCount, long invalidKeyCount,
                               long unkeyedErrorCount, long executionErrorCount,
                               long fieldDifferenceCount, long fieldErrorCount,
                               long skippedRecordDetails, long skippedFieldDetails,
                               long untrackedFieldObservations, long skippedDuplicateDetails,
                               Instant startedAt, Instant finishedAt, Duration elapsed,
                               TerminationReason terminationReason) {

    public long errorCount() {
        return comparisonErrorKeyCount + unkeyedErrorCount + executionErrorCount;
    }

    public boolean complete() {
        return terminationReason == TerminationReason.COMPLETED;
    }

    public boolean detailsTruncated() {
        return skippedRecordDetails != 0 || skippedFieldDetails != 0 || skippedDuplicateDetails != 0;
    }

    public boolean fullyMatched() {
        return complete() && matchedCount == totalComparedKeys
            && duplicateSourceKeyCount == 0 && duplicateTargetKeyCount == 0
            && invalidKeyCount == 0 && errorCount() == 0;
    }

    public Optional<BigDecimal> matchRate() {
        if (totalComparedKeys != 0) {
            return Optional.of(percentage(matchedCount, totalComparedKeys));
        }
        if (sourceCount == 0 && targetCount == 0 && fullyMatched()) {
            return Optional.of(BigDecimal.valueOf(100));
        }
        return Optional.empty();
    }

    public Optional<BigDecimal> comparisonCoverage() {
        return sharedKeyCount == 0 ? Optional.empty()
            : Optional.of(percentage(matchedCount + modifiedCount, sharedKeyCount));
    }

    private static BigDecimal percentage(long numerator, long denominator) {
        return BigDecimal.valueOf(numerator)
            .movePointRight(2)
            .divide(BigDecimal.valueOf(denominator), 6, RoundingMode.HALF_UP);
    }
}
