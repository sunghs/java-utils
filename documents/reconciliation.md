# 데이터 정합성 검증

서로 다른 입력을 식별키로 연결해 일치, 변경, 한쪽에만 있는 행, 중복, 오류를 보고합니다. Source와 Target은 비교 방향입니다. 어느 쪽에도 삽입이나 삭제를 수행하지 않습니다. Java 21의 기존 `java-utils` JAR에 포함되며 엔진에 별도 런타임 의존성이 필요하지 않습니다.

저장소에서 `./gradlew.bat build`를 실행하면 `build/libs/java-utils-1.0.0.jar`가 생성됩니다. 로컬 Gradle 프로젝트에서는 JAR을 복사한 위치에 맞춰 `implementation files('libs/java-utils-1.0.0.jar')`를 추가할 수 있습니다.

## 빠른 시작

```java
import java.util.List;
import java.util.Map;
import sunghs.java.utils.reconciliation.Reconciler;

var source = List.of(Map.of("id", 1, "email", "old@example.com"));
var target = List.of(Map.of("id", 1, "email", "new@example.com"));

var result = Reconciler.builder(source, target)
    .key("id")
    .include("email")
    .compare();

long modified = result.getSummary().modifiedCount();
var difference = result.getModifiedRecords().getFirst().differences().getFirst();
```

## 키와 필드 매핑

동일한 경로의 복합 키는 `.keys("companyId", "employeeId")`를 사용합니다. 서로 다른 경로의 단일 키는 `.keyMapping("legacyId", "id")`, 복합 키는 `.keyPaths(List.of("companyCode", "employeeNo"), List.of("companyId", "id"))`로 지정합니다. 함수로 키를 추출하려면 `.key(LegacyUser::id, NewUser::memberId)`를 사용합니다. 동일 타입에서는 `Reconciler.builder(source, target, User::id)`로 추론할 수 있습니다.

Map, JavaBean의 공개 getter, Record 컴포넌트와 상속된 공개 인스턴스 필드를 경로로 읽을 수 있습니다. 리플렉션은 선언 타입과 모듈의 접근 제한을 따릅니다. 접근할 수 없는 로컬 Record나 비공개 필드는 추출 함수를 사용합니다. `address.city`, `orders[0].amount` 같은 경로를 사용하며, 특수 문자가 들어 있는 Map 키도 함수로 읽을 수 있습니다. 키는 구성요소를 따로 유지하므로 문자열 연결 충돌이 없습니다. 타입이 다른 키는 구분합니다. `.normalizeKey(...)`로 양쪽 키 구성요소를 같은 불변 타입으로 변환할 수 있습니다.

```java
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import sunghs.java.utils.reconciliation.ComparisonPolicies;
import sunghs.java.utils.reconciliation.Reconciler;

record LegacyUser(long id, String fullName, BigDecimal amount, Instant transactionTime) {}
record NewUser(long memberId, String name, BigDecimal balance, Instant paidAt) {}

var time = Instant.parse("2026-12-04T00:00:00Z");
var source = List.of(new LegacyUser(7, " Kim ", new BigDecimal("10.00"), time));
var target = List.of(new NewUser(7, "Kim", new BigDecimal("10.01"), time.plusSeconds(2)));

var result = Reconciler.builder(source, target)
    .key(LegacyUser::id, NewUser::memberId)
    .fieldMapping("name", LegacyUser::fullName, NewUser::name)
    .fieldMapping("balance", LegacyUser::amount, NewUser::balance)
    .fieldMapping("time", LegacyUser::transactionTime, NewUser::paidAt)
    .normalizer("name", String::strip)
    .policy("balance", ComparisonPolicies.absoluteTolerance(new BigDecimal("0.01")))
    .policy("time", ComparisonPolicies.dateTolerance(Duration.ofSeconds(5)))
    .compare();
```

공개적으로 접근 가능한 타입끼리는 `.fieldMapping("balance", "amount", "balance")`로 경로를 연결할 수도 있습니다. 매핑을 설정하면 매핑한 논리 필드가 비교 범위입니다. 매핑이 없으면 양쪽에서 발견한 필드를 비교합니다. `.include(...)`로 범위를 좁히고, `.ignore(...)`는 선택된 경로와 그 하위를 제외합니다. 정책과 정규화는 논리 경로를 참조합니다. `.policy(...)`는 해당 필드에서 `.defaultPolicy(...)`를 대체합니다. 경로의 존재 여부를 확인한 뒤 정규화 함수를 등록 순서대로 실행하고 값을 비교합니다. 누락 필드는 존재하는 `null`과 구분합니다. 명시한 필드를 읽을 수 없는 경우 상세 결과에 표시됩니다.

## 비교 정책

- 기본 비교는 스칼라 타입과 값을 엄격하게 비교하고 구조형 값은 중첩 필드를 탐색합니다. `BigDecimal` scale 차이도 기본 비교에서 구분합니다.
- 문자열에는 `ignoreCase()`, `trim()`, `ignoreAllWhitespace()`, `nullOrEmpty()`를 선택해서 적용할 수 있습니다. 정규화 함수로 Unicode 정규화, 전화번호 형식 변환 등을 추가할 수 있습니다.
- 숫자에는 `absoluteTolerance(amount)`, `relativeTolerance(fraction)`, `percentageTolerance(percent)`를 제공합니다. 상대 오차는 Source 절댓값을 기준으로 계산하고, Source가 0이면 Target도 0이어야 합니다. 허용 오차 비교는 `NaN`과 무한대를 오류로 처리합니다.
- 날짜와 시간에는 `dateTolerance(Duration)`, `sameInstant()`, `sameDate(ZoneId)`, `instantPrecision(ChronoUnit)`을 제공합니다. 지역 시각을 절대 시점과 비교해야 한다면 `atZone(ZoneId)` 같은 명시적 정규화를 사용합니다. JVM 기본 시간대에 의존하지 않습니다.
- 배열과 리스트는 기본적으로 순서를 비교하며 Set은 순서 없이 비교합니다. `collectionUnordered()`는 중복 횟수도 보존합니다. `.collectionKey("orders", "orderId")`로 중첩 원소를 키로 비교할 수 있습니다. 임의의 비교 함수로 순서 없는 원소 매칭이 필요하면 컬렉션 전체에 사용자 정책을 적용합니다.
- 사용자 정책은 `.policy("phone", (String a, String b) -> ...)` 형태로, 정규화는 `.normalizer("phone", phoneNormalizer)` 형태로 등록합니다. 함수는 원본을 수정하지 않아야 합니다. 순환 참조나 깊이 제한 초과는 비교 오류로 집계합니다.

## 결과 해석

`result.getSummary()`는 입력 행 수, 유효 행·키 수, 키별 상태 수, 중복·오류 수, 필드 차이 수, 실행 시간을 제공합니다. `result.records()`에는 보관 모드에 따라 상세 결과가 들어 있습니다. `result.fieldStatistics()`는 논리 경로별 통계를 제공하며, 컬렉션의 원소 위치는 집계 시 일반화됩니다. 예를 들어 한 행에서 두 필드가 바뀌면 변경 키는 한 건이고 필드 차이는 두 건입니다.

기본 `DuplicateKeyPolicy.ERROR`는 중복 키를 보고하고 그 키의 비교를 보류합니다. `COLLECT`는 그룹 상세 수집을 요청하며, `KEEP_FIRST`와 `KEEP_LAST`는 대표 행을 비교하면서 중복을 별도 진단으로 남깁니다. 중복 그룹별 방향당 최대 1,000개 위치를 보관하고 정확한 전체 건수와 상세 생략 건수를 제공합니다. `COLLECT`에 `retainRecords(true)`를 함께 사용하면 같은 한도에서 중복 행 참조를 보관합니다. 중복 행 수는 방향별 그룹의 초과 행 수를 합산합니다. 유효 고유 키는 최종 상태에 한 번만 집계됩니다. Source 전용 키와 Target 전용 키는 각각 `SOURCE_ONLY`, `TARGET_ONLY`입니다.

정상 종료 시 일치율은 전체 유효 고유 키 합집합 대비 일치 키 비율입니다. 부분 결과는 종결된 키를 기준으로 계산합니다. 유효 키가 없고 양쪽 입력이 비어 정상 종료했다면 100%이며, 입력 오류가 있으면 미산정일 수 있습니다. `complete()`는 실행이 정상적으로 끝났는지 나타냅니다. 중복 또는 오류가 있는 결과는 `isFullyMatched()`가 거짓입니다. `detailsTruncated()` 및 생략 건수는 상세 보관 제한을 따로 표시합니다.

## 대용량 처리와 소스 수명

| 선택 | 사용 기준 |
| --- | --- |
| `HASH_INDEX` | 정렬되지 않은 입력을 비교합니다. 평균 키 매칭 비용은 입력 합계에 비례하며 키·대표 행 상태에 필요한 힙은 고유 키 수에 따라 증가합니다. |
| `SORTED_MERGE` | 키 정규화 이후 양쪽이 같은 비교자 기준으로 이미 정렬되어 있어야 합니다. 전체 키 인덱스를 보관하지 않으며, 정렬 위반은 종료 사유로 보고합니다. |
| `FULL`, `DIFFERENCES_ONLY` | 각각 모든 상세, 또는 차이·오류 상세를 보관합니다. `maxRecordDetails`와 `maxFieldDetails`로 상세를 제한할 수 있습니다. |
| `SUMMARY_ONLY`, `STREAMING` | 전체 상세를 보관하지 않습니다. `STREAMING`은 `.resultSink(...)`를 요구합니다. 해시 인덱스와 필드 통계의 메모리 비용은 별도로 발생합니다. |

`ReconcileDataSource.fromIterable`, `fromIterator`, `fromStream`으로 입력을 변환할 수 있습니다. Iterator와 Stream은 한 번만 열 수 있습니다. 엔진이 연 커서는 실행이 끝날 때 닫고, 전달한 Stream의 종료 책임은 커서가 열린 시점부터 엔진이 맡습니다. 다시 실행하려면 재사용 가능한 Iterable이나 매번 새 커서를 여는 소스를 사용합니다. JDBC나 파일 스트림을 연결할 때는 읽기 실패와 닫기 책임을 어댑터로 명시하고, 비교 대상의 기준 시점은 호출자가 맞춥니다. 기존 `ExcelParser`가 반환한 Map의 리스트는 바로 전달할 수 있습니다.

엔진은 순차 실행하고, 진행·결과 콜백은 호출 스레드에서 실행합니다. `.onProgress(interval, listener)`는 알려진 경우에만 총 행 수를 제공합니다. `.cancellation(signal)`과 `.timeout(duration)`은 협력적 중단입니다. 블로킹 작업에는 소스 자체의 타임아웃이 필요합니다. 빌더, 커서, 가변 입력은 동시에 사용하지 않습니다. 재사용할 수 있는 소스와 스레드 안전한 함수로 구성한 `Reconciler`는 호출마다 새 실행 상태를 사용합니다.

## 오류, 보고서와 민감정보

잘못된 설정은 `InvalidReconciliationConfigurationException`으로 전달합니다. 기본 `COLLECT_AND_CONTINUE`는 행 또는 키 비교 오류를 기록하고, 계속 처리하기 어려운 입력·콜백 오류는 부분 결과의 종료 사유로 제공합니다. `FAIL_FAST`는 `ReconciliationExecutionException`을 던지며 이용 가능한 부분 결과를 함께 제공합니다.

기본 상세에는 원본 객체와 필드값이 들어가지 않습니다. `.valueCapture(ValueCapture.DISPLAY)`와 `.masker(...)`로 공유 가능한 표시값을 만들 수 있습니다. `ORIGINAL`이나 `.retainRecords(true)`를 선택하면 원본 참조가 들어갈 수 있습니다. 상세 결과와 콜백의 식별키·동적 Map 경로도 애플리케이션의 개인정보 정책에 따라 다룹니다. `TextReportExporter.format(result)`는 기본적으로 집계만 출력합니다. `format(result, true)`는 필드 경로와 건수를 포함합니다.

## 성능 측정 및 현재 범위

```powershell
./gradlew.bat build
java -Xms256m -Xmx1024m --class-path build/libs/java-utils-1.0.0.jar --source 21 src/test/java/sunghs/java/utils/reconciliation/ReconcileBenchmark.java 100000 100000 SORTED_MERGE SUMMARY_ONLY true 10 0 3
```

인수 순서는 Source 수, Target 수, 전략, 결과 모드, 함수 사용 여부, 변경 빈도, 중첩 깊이, 측정 반복 수입니다. 1회 워밍업 후 실행 시간, 초당 행 수, 시작 힙, 5ms 샘플 기준 최대 힙, GC 횟수와 누적 시간을 CSV 형식으로 출력합니다. 샘플 최대값은 절대 메모리 한도가 아닙니다.

Windows, Ryzen 5 5600H, Temurin 21.0.13.1, G1 GC, `-Xms128m -Xmx768m`에서 측정했습니다. 호출 함수로 키와 값을 읽고 10%가 달라지는 정렬된 생성형 입력을 `SUMMARY_ONLY`로 비교했습니다. 각 시나리오는 별도 JVM에서 워밍업 1회와 측정 2회를 실행했습니다.

| 양쪽 각각의 행 수 | HASH_INDEX 시간 | HASH_INDEX 최대 힙 | SORTED_MERGE 시간 | SORTED_MERGE 최대 힙 |
| ---: | ---: | ---: | ---: | ---: |
| 100 | 4.3~4.9 ms | 6 MiB | 4.8~6.8 ms | 6 MiB |
| 10,000 | 38.4~43.4 ms | 29 MiB | 33.5~42.9 ms | 38 MiB |
| 100,000 | 58.8~80.8 ms | 180 MiB | 44.0~167.2 ms | 74 MiB |
| 1,000,000 | 658~1,140 ms | 759 MiB | 417~443 ms | 135 MiB |

100만 행씩에서 양쪽 합산 처리량은 해시 인덱스가 초당 약 175만~304만 행, 정렬 병합이 약 451만~480만 행이었습니다. GC 누적 시간은 각각 213~407 ms, 5~8 ms였습니다. 10만 행씩의 해시 비교에서 경로 접근은 167~220 ms, 함수 접근에 중첩 깊이 4를 적용하면 318~335 ms였습니다. 상세 수집 모드인 `DIFFERENCES_ONLY`와 `FULL`은 기본 10,000건 한도에서 각각 87~156 ms, 81~120 ms였습니다. 불일치율 0%와 50% 및 10만 대 2만의 비대칭 입력도 측정했습니다. 행 생성 시간과 JVM 힙 샘플이 포함된 소규모 반복 측정이므로 실제 데이터의 처리량과 메모리는 행 크기, 구성, JVM에 따라 달라집니다.

이 버전은 JVM 내 순차 비교, Java 소스 연결, 텍스트 보고서를 제공합니다. 외부 정렬·디스크 파티셔닝, 병렬 비교, JDBC·CSV·JSON 전용 어댑터, CSV·JSON·Excel 보고서는 후속 범위입니다.

## 구현 검증

| 단계 | 구현 및 검증 |
| --- | --- |
| 1. 기본 엔진 | `Reconciler`, `ReconcileBuilder`, `ReconcileKey`, 해시 인덱스와 결과 모델을 추가했습니다. 합집합 집계, 키 타입, 복합 키 충돌과 양쪽 입력 방향을 검사했습니다. |
| 2. 필드 엔진 | `FieldAccess`와 `FieldEngine`으로 경로, 매핑, 누락·null, 순환을 검사했습니다. 정규화로 누락 키를 대체하는 경우와 명시적 매핑 밖의 정책도 회귀 테스트로 확인했습니다. |
| 3. 비교 정책 | `ComparisonPolicies`로 문자열, 금융 수치, 시간대, 컬렉션 및 사용자 정책을 검사했습니다. 순서 없는 컬렉션 안에서 임의의 원소 비교 정책을 적용하는 기능은 후속 범위입니다. |
| 4. 대용량 | 정렬 병합, 취소, 상세 상한, 리소스 종료와 전략별 집계 동등성을 검사했습니다. 상단 성능 표는 두 전략의 같은 입력을 대조한 결과입니다. |
| 5. 연동 | Java 입력 어댑터와 텍스트 보고서를 추가했습니다. 일회성 소스, 예외 시 종료, 보고서의 민감값 비표시를 검사했습니다. |
| 6. 최종 검증 | Windows의 Java 21에서 전체 테스트 87개를 실행했고 실패와 건너뜀은 없었습니다. JAR, Javadoc을 생성하고 이 문서의 두 Java 예제를 JAR만 클래스패스에 올려 검증했습니다. |

실행 명령은 `./gradlew.bat --offline --no-daemon build javadoc`입니다. 별도의 임시 Gradle 초기화 스크립트로 JaCoCo를 적용한 결과, `Engine`의 라인·분기 커버리지는 91.32%·87.63%, `FieldEngine`은 83.33%·57.32%였습니다. 두 클래스 모두 라인·분기 90% 목표를 전부 충족하지 못했습니다. Javadoc은 생성됐으며 일부 API의 태그 누락 경고가 남아 있습니다.
