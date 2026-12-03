# 키 기반 중복 제거

키별 첫 번째 항목을 남기고 입력 순서를 보존합니다.

## 사용 예시

```java
import java.util.List;
import sunghs.java.utils.validation.DeduplicationUtils;

record Product(int id, String name) {}

var products = List.of(new Product(2, "A"), new Product(1, "B"), new Product(2, "C"));
var unique = DeduplicationUtils.deduplication(products, Product::id);
// [Product[id=2, name=A], Product[id=1, name=B]]
```

## 동작과 제약

- 두 번째 인자로 각 항목에서 비교할 키를 추출하는 함수를 전달합니다. 키가 `null`인 항목도 같은 키로 취급해 첫 번째 항목을 남깁니다.
- 메서드는 중복을 제거한 새 리스트를 반환합니다.
