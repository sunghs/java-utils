package sunghs.java.utils.reconciliation.report;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Optional;
import sunghs.java.utils.exception.JavaUtilsException;
import sunghs.java.utils.reconciliation.result.ReconcileResult;
import sunghs.java.utils.reconciliation.result.ReconcileSummary;

/**
 * 정합성 검증 통계를 텍스트로 출력합니다. 기본 출력에는 키와 필드값이 포함되지 않습니다.<br>
 * Renders reconciliation statistics as text. Keys and field values are never printed.
 */
public final class TextReportExporter {

    private TextReportExporter() {
    }

    /**
     * 레코드와 필드 경로를 공개하지 않고 요약을 반환합니다.<br>
     * Returns a summary without exposing records or field paths.
     *
     * @param result 정합성 검증 결과<br>
     *     reconciliation result
     * @return 텍스트 보고서<br>
     *     text report
     */
    public static String format(ReconcileResult result) {
        return format(result, false);
    }

    /**
     * 요약을 반환하며, 요청한 경우 논리 필드 경로별 통계를 포함합니다.<br>
     * Returns a summary, optionally including statistics by logical field path.
     *
     * @param result 정합성 검증 결과<br>
     *     reconciliation result
     * @param includeFieldPaths 필드별 통계를 출력할지 여부<br>
     *     whether to print per-field statistics
     * @return 텍스트 보고서<br>
     *     text report
     */
    public static String format(ReconcileResult result, boolean includeFieldPaths) {
        StringBuilder output = new StringBuilder();
        try {
            write(result, output, includeFieldPaths);
        } catch (IOException impossible) {
            throw new AssertionError(impossible);
        }
        return output.toString();
    }

    /**
     * 요약을 출력합니다. 출력 객체를 닫거나 플러시하지 않습니다.<br>
     * Writes the summary without closing or flushing the output.
     *
     * @param result 정합성 검증 결과<br>
     *     reconciliation result
     * @param output 보고서 출력 대상<br>
     *     report destination
     * @throws IOException 보고서를 기록할 수 없는 경우<br>
     *     if the report cannot be written
     */
    public static void write(ReconcileResult result, Appendable output) throws IOException {
        write(result, output, false);
    }

    /**
     * 요약과 선택한 필드별 통계를 출력합니다. 동적으로 생성되는 필드 경로에 민감한
     * 정보가 들어 있는지 확인한 뒤 출력 옵션을 활성화합니다.<br>
     * Writes the summary and optional per-field statistics. Check dynamic field paths
     * for sensitive information before enabling their output.
     *
     * @param result 정합성 검증 결과<br>
     *     reconciliation result
     * @param output 보고서 출력 대상<br>
     *     report destination
     * @param includeFieldPaths 필드별 통계를 출력할지 여부<br>
     *     whether to print per-field statistics
     * @throws IOException 보고서를 기록할 수 없는 경우<br>
     *     if the report cannot be written
     */
    public static void write(ReconcileResult result, Appendable output, boolean includeFieldPaths)
            throws IOException {
        JavaUtilsException.requireNonNull(result, "result");
        JavaUtilsException.requireNonNull(output, "output");

        ReconcileSummary summary = result.summary();
        output.append("DATA RECONCILIATION REPORT\n");
        line(output, "Source rows", summary.sourceCount());
        line(output, "Target rows", summary.targetCount());
        line(output, "Finalized union keys", summary.totalComparedKeys());
        line(output, "Matched", summary.matchedCount());
        line(output, "Modified", summary.modifiedCount());
        line(output, "Source only", summary.sourceOnlyCount());
        line(output, "Target only", summary.targetOnlyCount());

        output.append('\n');
        line(output, "Duplicate source keys", summary.duplicateSourceKeyCount());
        line(output, "Duplicate target keys", summary.duplicateTargetKeyCount());
        line(output, "Excess duplicate rows", summary.duplicateRecordCount());
        line(output, "Invalid keys", summary.invalidKeyCount());
        line(output, "Errors", summary.errorCount());
        line(output, "Field differences", summary.fieldDifferenceCount());

        output.append('\n');
        line(output, summary.complete() ? "Match rate" : "Finalized match rate", percentage(summary.matchRate()));
        line(output, "Comparison coverage", percentage(summary.comparisonCoverage()));
        line(output, "Elapsed time (ms)", summary.elapsed().toMillis());
        line(output, "Complete", summary.complete());
        line(output, "Details truncated", summary.detailsTruncated());
        line(output, "Termination", summary.terminationReason().name());

        if (includeFieldPaths && !result.fieldStatistics().isEmpty()) {
            output.append("\nFIELD STATISTICS\n");
            for (var entry : result.fieldStatistics().entrySet()) {
                var stats = entry.getValue();
                appendEscapedPath(output, entry.getKey());
                output.append("  compared=")
                    .append(Long.toString(stats.comparedCount()))
                    .append("  matched=")
                    .append(Long.toString(stats.matchedCount()))
                    .append("  mismatches=")
                    .append(Long.toString(stats.mismatchCount()))
                    .append("  errors=")
                    .append(Long.toString(stats.errorCount()))
                    .append('\n');
            }
        }
    }

    private static void line(Appendable output, String name, Object value) throws IOException {
        output.append(name)
            .append(" : ")
            .append(value.toString())
            .append('\n');
    }

    private static String percentage(Optional<BigDecimal> rate) {
        return rate.map(value -> value.toPlainString() + "%")
            .orElse("n/a");
    }

    private static void appendEscapedPath(Appendable output, String path) throws IOException {
        for (int offset = 0; offset < path.length();) {
            int codePoint = path.codePointAt(offset);
            int type = Character.getType(codePoint);
            if (codePoint == '\\') {
                output.append("\\\\");
            } else if (Character.isISOControl(codePoint) || type == Character.FORMAT
                    || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR) {
                output.append("\\u{")
                    .append(Integer.toHexString(codePoint))
                    .append('}');
            } else {
                output.append(new String(Character.toChars(codePoint)));
            }
            offset += Character.charCount(codePoint);
        }
    }
}
