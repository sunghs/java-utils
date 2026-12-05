package sunghs.java.utils.reconciliation.report;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.reconciliation.Reconciler;
import sunghs.java.utils.reconciliation.result.FieldStatistics;
import sunghs.java.utils.reconciliation.result.ReconcileResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 텍스트 보고서의 집계, 개인정보 노출 여부와 출력 오류 처리를 검증합니다.<br>
 * Verifies the counts, privacy defaults, and output failure handling of text reports.
 */
class TextReportExporterTest {

    @Test
    void defaultReportOmitsPathsAndNeverPrintsRecordValues() {
        ReconcileResult result = modifiedResult();

        String summary = TextReportExporter.format(result);
        assertTrue(summary.contains("Modified : 1"));
        assertTrue(summary.contains("Field differences : 1"));
        assertFalse(summary.contains("private-path"));
        assertFalse(summary.contains("secret"));

        String detailed = TextReportExporter.format(result, true);
        assertTrue(detailed.contains("[\"private-path\"]  compared=1  matched=0  mismatches=1"));
        assertFalse(detailed.contains("secret"));
    }

    @Test
    void escapesControlCharactersInOptInFieldPaths() {
        ReconcileResult original = modifiedResult();
        ReconcileResult result = new ReconcileResult(original.summary(), original.records(),
            Map.of("field\nnext\u202E", new FieldStatistics(1, 0, 1, 0)), original.runIssue());

        String report = TextReportExporter.format(result, true);
        assertTrue(report.contains("field\\u{a}next\\u{202e}"));
        assertFalse(report.contains("field\nnext"));
    }

    @Test
    void propagatesOutputFailureWithoutClosingOrFlushing() {
        Writer output = new Writer() {
            @Override
            public void write(char[] buffer, int offset, int length) throws IOException {
                throw new IOException("fixture");
            }

            @Override
            public void flush() {
                throw new AssertionError("report must not flush caller-owned output");
            }

            @Override
            public void close() {
                throw new AssertionError("report must not close caller-owned output");
            }
        };

        assertEquals("fixture",
            assertThrows(IOException.class, () -> TextReportExporter.write(modifiedResult(), output)).getMessage());
    }

    private static ReconcileResult modifiedResult() {
        return Reconciler.builder(
                List.of(Map.of("id", "secret-key", "private-path", "secret-source")),
                List.of(Map.of("id", "secret-key", "private-path", "secret-target")))
            .key("id")
            .compare();
    }
}
