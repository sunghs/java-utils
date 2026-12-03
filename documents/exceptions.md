# 예외 처리

기능별 예외 타입과 오류 코드로 실패를 처리합니다.

## 사용 예시

```java
import sunghs.java.utils.cipher.Aes128;
import sunghs.java.utils.exception.InvalidCipherKeyException;
import sunghs.java.utils.exception.JavaUtilsException;

try {
    new Aes128("too-short");
} catch (InvalidCipherKeyException e) {
    System.err.println(e.getMessage());
} catch (JavaUtilsException e) {
    System.err.println(e.getCode());
}
```

## 동작과 제약

- 가능하면 `InvalidCipherKeyException`, `ExcelParsingException`, `IncompleteDownloadException`처럼 해당 기능의 구체적인 예외 타입을 처리합니다.
- `JavaUtilsException`의 `getCode()`는 오류 식별자, `getMessage()`는 메시지, `getCause()`는 원본 예외가 있을 때 그 원인을 반환합니다. 메시지 템플릿은 `src/main/resources/sunghs/java/utils/exception/messages.properties`에서 관리합니다.
- [ZIP 압축 및 해제](zip.md)도 공용 메시지 리소스를 읽으며, JDK의 `IOException`과 `IllegalArgumentException`으로 실패를 전달합니다.
