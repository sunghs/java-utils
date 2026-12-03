package sunghs.java.utils.file;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 테스트마다 통합 문서를 생성해 두 스프레드시트 형식을 확인합니다.<br>
 * Checks both spreadsheet formats using workbooks generated for each test.
 */
class ExcelParserTest {

    /**
     * 중복 헤더의 접미사가 다른 원본 헤더 이름을 차지하지 않습니다.<br>
     * Suffixes for duplicate headers do not take an existing header name.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void keepsExplicitHeadersWhenGeneratingDuplicateSuffixes(boolean xlsx, @TempDir Path directory)
            throws IOException {
        Path path = directory.resolve(xlsx ? "headers.xlsx" : "headers.xls");

        try (Workbook workbook = xlsx ? new XSSFWorkbook() : new HSSFWorkbook();
             var output = Files.newOutputStream(path)) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("Label");
            header.createCell(1).setCellValue("Label");
            header.createCell(2).setCellValue("Label_2");

            var data = sheet.createRow(1);
            data.createCell(0).setCellValue("first");
            data.createCell(1).setCellValue("duplicate");
            data.createCell(2).setCellValue("explicit");
            workbook.write(output);
        }
        assertEquals(List.of(Map.of("Label", "first", "Label_3", "duplicate", "Label_2", "explicit")),
            new ExcelParser(true).parse(path.toFile(), 0));
    }

    /**
     * 두 통합 문서 형식에서 누락된 행, 중복 헤더, 수식을 처리합니다.<br>
     * Sparse rows, duplicate headers, and formulas are read in either workbook format.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsHeadersAndPreservesDataColumns(boolean xlsx, @TempDir Path directory) throws IOException {
        Path path = directory.resolve(xlsx ? "records.xlsx" : "records.xls");

        try (Workbook workbook = xlsx ? new XSSFWorkbook() : new HSSFWorkbook();
             var output = Files.newOutputStream(path)) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(3);
            header.createCell(0).setCellValue("Label");
            header.createCell(2).setCellValue("Label");

            var data = sheet.createRow(7);
            data.createCell(0).setCellValue("합계");
            data.createCell(1).setCellFormula("6*7");
            data.createCell(2).setCellValue("checked");
            workbook.write(output);
        }
        assertEquals(List.of(Map.of("Label", "합계", "1", "42", "Label_2", "checked")),
            new ExcelParser(true).parse(path.toFile(), 0));
        assertEquals(List.of(Map.of("0", "Label", "2", "Label"),
            Map.of("0", "합계", "1", "42", "2", "checked")), new ExcelParser(false).parse(path.toFile(), 0));
    }

    /**
     * 빈 시트와 헤더만 있는 시트에서는 데이터 행이 생성되지 않습니다.<br>
     * Empty sheets and header-only sheets produce no data rows.
     */
    @Test
    void returnsEmptyDataForSheetsWithoutRows(@TempDir Path directory) throws IOException {
        Path path = directory.resolve("empty.xlsx");

        try (var workbook = new XSSFWorkbook(); var output = Files.newOutputStream(path)) {
            workbook.createSheet("empty");
            workbook.createSheet("header")
                .createRow(1)
                .createCell(0)
                .setCellValue("name");
            workbook.write(output);
        }
        assertEquals(List.of(), new ExcelParser(false).parse(path.toFile(), 0));
        assertEquals(List.of(), new ExcelParser(true).parse(path.toFile(), 1));
        assertEquals(List.of(Map.of("0", "name")), new ExcelParser(false).parse(path.toFile(), 1));
    }
}
