# Excel 파싱

XLS·XLSX의 지정한 시트를 행별 맵으로 읽고 수식을 평가합니다.

## 사용 예시

```java
import java.io.File;
import java.util.List;
import java.util.Map;
import sunghs.java.utils.file.ExcelParser;

var file = new File("reports.xlsx");
List<Map<String, String>> withHeader = new ExcelParser(true).parse(file, 0);
List<Map<String, String>> withoutHeader = new ExcelParser(false).parse(file, 0);
```

## 동작과 제약

- 시트 번호는 0부터 시작합니다. `true`는 첫 번째 실제 행을 헤더로 사용하고, `false`는 첫 행도 데이터에 포함합니다.
- 헤더를 사용하지 않거나 해당 열의 헤더가 비어 있으면 열 번호를 키로 사용합니다. 중복 키에는 `_2`, `_3` 같은 접미사를 붙입니다. 정의되지 않은 행과 셀은 건너뜁니다.
- 셀 값은 표시 형식을 적용한 문자열이며 수식은 평가한 값을 반환합니다. 읽을 행이 없으면 빈 리스트를 반환하고, 파일이나 시트를 읽을 수 없으면 `ExcelParsingException`을 던집니다.
