# 힙 덤프

HotSpot JVM의 힙을 HPROF 파일로 저장하고 해당 디렉터리의 덤프를 정리합니다.

## 사용 예시

```java
import java.nio.file.Path;
import sunghs.java.utils.memory.HeapDumpMaker;

var maker = new HeapDumpMaker(Path.of("diagnostics", "heap"));
var dump = maker.dump(true);
if (dump != null) {
    System.out.println(dump.getFilename());
}
```

## 동작과 제약

- 인자 없는 생성자는 현재 작업 디렉터리의 `heap` 폴더를 사용합니다. `dump(true)`는 살아 있는 객체만 포함하고, `dump()`와 `dump(false)`는 전체 힙의 객체를 대상으로 합니다.
- 성공하면 Spring `Resource`를 반환합니다. JVM이 덤프를 만들 수 없으면 `null`을 반환하고 실패를 로그에 기록합니다.
- 새 덤프를 만들 때 기존 덤프를 보존합니다. 정리하려면 `maker.delete(Path.of("diagnostics", "heap"))`를 명시적으로 호출합니다. 지정한 폴더에서 덤프 파일명 규칙과 일치하는 일반 파일을 삭제합니다.
