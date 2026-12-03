package sunghs.java.utils.exception;

import java.io.Serial;

/**
 * 엑셀 통합 문서나 시트를 읽거나 해석할 수 없을 때 발생합니다.<br>
 * Indicates that an Excel workbook or sheet could not be read or parsed.
 */
public final class ExcelParsingException extends JavaUtilsException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ExcelParsingException(Throwable cause, int sheetIndex) {
        super("excel.parse.failed", cause, sheetIndex);
    }
}
