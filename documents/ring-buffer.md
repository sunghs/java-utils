# 동시성 링 버퍼

고정 용량의 스레드 안전 FIFO 버퍼로 항목을 추가하고 꺼냅니다.

## 사용 예시

```java
import sunghs.java.utils.struct.ConcurrentRingBuffer;

var buffer = new ConcurrentRingBuffer<String>(2);
buffer.push("first");  // true
buffer.push("second"); // true
buffer.push("third");  // false
String first = buffer.pop(); // first
```

## 동작과 제약

- 용량은 양수여야 합니다. `push`는 빈 자리가 있으면 `true`를 반환하고, 가득 찼으면 기존 항목을 보존하고 `false`를 반환합니다. `null` 항목은 허용하지 않습니다.
- `pop`은 가장 오래된 항목을 반환하며, 비어 있으면 `null`을 반환합니다. `size()`는 현재 항목 수, `getCapacity()`는 최대 용량을 반환합니다. `clear()`는 모든 항목을 비웁니다.
- `get(index)`는 용량으로 인덱스를 순환시켜 실제 저장 슬롯을 읽습니다. 예를 들어 용량이 2이면 `get(2)`는 0번 슬롯을 읽습니다.
