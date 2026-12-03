package sunghs.java.utils.file;

import sunghs.java.utils.exception.ExcelParsingException;
import sunghs.java.utils.exception.JavaUtilsException;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * XLS와 XLSX 시트를 열 순서가 유지되는 행별 맵으로 읽습니다.<br>
 * Reads XLS and XLSX sheets into ordered row maps.
 */
public class ExcelParser {

    private final boolean isHeader;

    public ExcelParser(final boolean isHeader) {
        this.isHeader = isHeader;
    }

    /**
     * 헤더를 사용하면 첫 번째로 정의된 행을 헤더로 처리하며, 없는 행은 건너뜁니다.
     * 데이터 행이 없으면 빈 리스트를 반환합니다.<br>
     * Uses the first defined row as the header when enabled. Missing rows are skipped.
     * When there are no data rows, returns an empty list.
     *
     * @throws ExcelParsingException 통합 문서나 시트를 읽을 수 없는 경우<br>
     *     if the workbook or sheet cannot be read
     */
    public List<Map<String, String>> parse(final File excelFile, final int sheetIndex) {
        JavaUtilsException.requireNonNull(excelFile, "excelFile");

        try (Workbook workbook = WorkbookFactory.create(excelFile, null, true)) {
            Sheet sheet = workbook.getSheetAt(sheetIndex);
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper()
                .createFormulaEvaluator();

            Row header = isHeader ? sheet.getRow(sheet.getFirstRowNum()) : null;
            Map<Integer, String> keys = readHeaderNames(header, formatter, evaluator);
            Set<String> usedKeys = new HashSet<>(keys.values());
            Set<String> assignedHeaders = new HashSet<>();
            Map<String, Integer> nextSuffix = new HashMap<>();
            keys.replaceAll((column, name) -> assignedHeaders.add(name)
                ? name : uniqueKey(name, usedKeys, nextSuffix));

            List<Map<String, String>> result = new ArrayList<>();

            for (Row row : sheet) {
                if (header != null && row.getRowNum() == header.getRowNum()) {
                    continue;
                }

                Map<String, String> values = new LinkedHashMap<>();
                for (Cell cell : row) {
                    int column = cell.getColumnIndex();
                    String key = keys.computeIfAbsent(column,
                        index -> uniqueKey(Integer.toString(index), usedKeys, nextSuffix));
                    values.put(key, formatter.formatCellValue(cell, evaluator));
                }
                result.add(values);
            }
            return result;
        } catch (IOException | RuntimeException e) {
            throw new ExcelParsingException(e, sheetIndex);
        }
    }

    private static Map<Integer, String> readHeaderNames(Row header, DataFormatter formatter,
                                                        FormulaEvaluator evaluator) {
        Map<Integer, String> names = new LinkedHashMap<>();
        if (header != null) {
            for (Cell cell : header) {
                String name = formatter.formatCellValue(cell, evaluator);
                if (!name.isBlank()) {
                    names.put(cell.getColumnIndex(), name);
                }
            }
        }
        return names;
    }

    private static String uniqueKey(String name, Set<String> usedKeys, Map<String, Integer> nextSuffix) {
        if (usedKeys.add(name)) {
            return name;
        }
        int suffix = nextSuffix.getOrDefault(name, 2);
        String key;
        do {
            key = name + "_" + suffix++;
        } while (!usedKeys.add(key));
        nextSuffix.put(name, suffix);
        return key;
    }
}
