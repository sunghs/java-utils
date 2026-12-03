# 바이트 배열과 이진 문자열 변환

바이트 배열을 이진 문자열로 바꾸고 다시 바이트 배열로 복원합니다.

## 사용 예시

```java
import sunghs.java.utils.convert.BinaryConverter;

var converter = new BinaryConverter();
String bits = converter.convertBinaryToString(new byte[]{5, -1});
// 0000010111111111
byte[] bytes = converter.convertStringToBinary(bits); // [5, -1]

var narrow = new BinaryConverter(3);
String lowBits = narrow.convertBinaryToString(new byte[]{9}); // 001
```

## 동작과 제약

- 기본 폭은 바이트당 8비트입니다. 1~7비트 폭을 지정하면 각 바이트의 하위 비트만 변환합니다.
- 복원할 문자열은 `0`과 `1`로 구성되고 길이가 지정한 폭의 배수여야 합니다. 빈 문자열은 빈 배열로 복원합니다.
