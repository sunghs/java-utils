# 문자열 자리표시자 치환

문자열의 자리표시자를 맵에 들어 있는 값으로 치환합니다.

## 사용 예시

```java
import java.util.Map;
import sunghs.java.utils.string.StringMapper;

String result = StringMapper.doReplace("안녕하세요, ${user-name}님!", Map.of("user-name", "민수"));
// 안녕하세요, 민수님!
String regexResult = StringMapper.doReplaceWithRegEx("비용은 ${price}", Map.of("price", "$10"));
// 비용은 $10
```

## 동작과 제약

- `doReplace`는 중괄호가 들어 있지 않은 키를 처리합니다. `doReplaceWithRegEx`는 영문 대소문자와 숫자 패턴에 맞는 키를 처리합니다.
- 키가 없거나 대응하는 값이 `null`이면 빈 문자열을 넣습니다. 원본의 자리표시자를 한 번씩만 치환하고, 값 안의 `$`, 역슬래시 또는 새 자리표시자는 그대로 삽입합니다.
