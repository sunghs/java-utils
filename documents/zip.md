# ZIP 압축 및 해제

파일이나 디렉터리를 ZIP으로 압축하고, ZIP을 새 디렉터리에 풉니다.

## 사용 예시

```java
import java.nio.file.Path;
import sunghs.java.utils.file.ZipUtils;

ZipUtils.zip(Path.of("reports"), Path.of("reports.zip"));
ZipUtils.unzip(Path.of("reports.zip"), Path.of("extracted-reports"));
ZipUtils.unzip(Path.of("reports.zip"), Path.of("preview"), 20L * 1024 * 1024, 500);
```

## 동작과 제약

- `ZipUtils.java`는 JDK 표준 API만 사용합니다. 디렉터리를 압축하면 루트 자체 대신 그 안의 파일과 빈 하위 디렉터리를 담습니다. 단일 파일은 파일명으로 저장합니다.
- 새 ZIP 파일과 새 압축 해제 디렉터리의 상위 디렉터리는 이미 존재해야 합니다. 기존 대상은 덮어쓰지 않고, 입력 디렉터리 안에는 그 디렉터리의 ZIP을 만들 수 없습니다.
- 기본 압축 해제 한도는 전체 1 GiB와 항목 10,000개입니다. `unzip(archive, directory, maxBytes, maxEntries)`로 바꿀 수 있습니다. 대상 밖을 가리키는 경로, 중복 항목, 손상된 파일은 거부합니다.
- ZIP 또는 파일 처리 실패는 `IOException`으로 전달합니다. 음수 한도에는 `IllegalArgumentException`이 발생합니다.
- ZIP 검증 메시지는 공용 `messages.properties`에서 읽습니다. 소스를 별도로 가져가는 경우 [메시지 리소스](../src/main/resources/sunghs/java/utils/exception/messages.properties)도 클래스패스의 `sunghs/java/utils/exception/` 아래에 둡니다.
