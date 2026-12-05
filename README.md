# java-utils 자바 유틸 모음
자주 쓰이는 내용들인데, docs 보고 구현하기엔 시간 소모가 많고, 구글링 하기는 애매한 기능들을 개발해서 넣은 프로젝트입니다.

각종 테스트 코드를 거쳐 pass 한 소스만 commit 하고 있습니다.

필요한 유틸리티를 개별적으로 가져다 쓸 수 있도록 구현합니다. 예외 처리에는 공용 `exception` 패키지와 메시지 리소스를 사용합니다.

최대한 dependency는 줄이고, Pure Java 형태로 구현할 수 있도록 하였습니다.


### 개발환경 (Dev Environment)
- 빌드와 테스트에는 JDK 21이 필요합니다. Gradle은 Java 21 툴체인과 `--release 21`로 소스를 컴파일합니다.
- 빌드한 JAR을 실행하려면 Java 21 이상이 필요합니다.
- Gradle 버전은 `gradle/wrapper/gradle-wrapper.properties`에서 관리합니다.

Windows에서는 `./gradlew.bat build`, macOS와 Linux에서는 `./gradlew build`로 테스트와 JAR 빌드를 실행합니다. 테스트 데이터는 실행 중 생성되며 개인 경로의 파일이나 외부 다운로드 서버를 사용하지 않습니다.

## 기능 목록

| 분류 | 기능 | 제공 클래스 | 명세 |
| --- | --- | --- | --- |
| 암호화 | [AES-128](documents/aes.md) | `Aes128` | AES-GCM으로 문자열을 인증 암호화하고 기존 AES-CBC 데이터와 호환합니다. |
| 암호화 | [RSA](documents/rsa.md) | `Rsa` | 키 쌍을 생성하고 RSA-OAEP 또는 기존 PKCS#1 v1.5 형식으로 문자열을 처리합니다. |
| 암호화 | [SEED-128](documents/seed.md) | `Seed128` | 기존 SEED-CBC 형식의 문자열을 암호화하고 복호화합니다. |
| 암호화 | [문자열 해시](documents/hash.md) | `HashCipher` | UTF-8 문자열의 MD5 또는 SHA-256 다이제스트를 반환합니다. |
| 변환 | [바이트 배열과 이진 문자열 변환](documents/binary-converter.md) | `BinaryConverter` | 바이트 배열을 이진 문자열로 바꾸고 다시 바이트 배열로 복원합니다. |
| 파일 | [Excel 파싱](documents/excel-parser.md) | `ExcelParser` | XLS·XLSX의 지정한 시트를 행별 맵으로 읽고 수식을 평가합니다. |
| 파일 | [URL 단일 다운로드](documents/url-download.md) | `UrlResourceDownloader` | URL의 내용을 파일로 저장하고 기록한 바이트 수를 반환합니다. |
| 파일 | [URL 일괄 다운로드와 병합](documents/url-multi-download.md) | `UrlMultiResourceDownloader` | 번호가 붙은 URL들을 병렬 다운로드하고 파일의 바이트를 순서대로 연결합니다. |
| 파일 | [ZIP 압축 및 해제](documents/zip.md) | `ZipUtils` | 파일이나 디렉터리를 ZIP으로 압축하고, ZIP을 새 디렉터리에 풉니다. |
| 이미지 | [이미지 읽기와 형식 확인](documents/image-files.md) | `ImageFileUtils`, `ImageFormats` | 파일 내용에서 이미지 형식을 식별하고 `BufferedImage`로 읽습니다. |
| 이미지 | [이미지 크기 조절](documents/image-resize.md) | `ImageResizer` | 이미지를 지정한 픽셀 너비와 높이로 조절합니다. |
| 이미지 | [이미지 회전](documents/image-rotate.md) | `ImageRotator` | 이미지를 중심 기준으로 회전하고 결과에 맞춰 캔버스를 확장합니다. |
| JVM | [힙 덤프](documents/heap-dump.md) | `HeapDumpMaker` | HotSpot JVM의 힙을 HPROF 파일로 저장하고 해당 디렉터리의 덤프를 정리합니다. |
| 문자열 | [문자열 자리표시자 치환](documents/string-mapper.md) | `StringMapper` | 문자열의 자리표시자를 맵에 들어 있는 값으로 치환합니다. |
| 자료구조 | [동시성 링 버퍼](documents/ring-buffer.md) | `ConcurrentRingBuffer` | 고정 용량의 스레드 안전 FIFO 버퍼로 항목을 추가하고 꺼냅니다. |
| 검증 | [키 기반 중복 제거](documents/deduplication.md) | `DeduplicationUtils` | 키별 첫 번째 항목을 남기고 입력 순서를 보존합니다. |
| 검증 | [데이터 정합성 검증](documents/reconciliation.md) | `Reconciler` | 두 입력을 키로 연결해 일치·변경·한쪽에만 있는 행·중복·필드 차이와 통계를 확인합니다. |
| 공통 | [예외 처리](documents/exceptions.md) | `JavaUtilsException` | 기능별 예외 타입과 오류 코드로 실패를 처리합니다. |

---
### 2021-12-23
불필요한 SpringBoot 구조를 없애고 Gradle을 빌드툴로 사용하는 Java 프로젝트로 재편한 뒤, 필요한 dependency만 따로 추가
- slf4j 구현체 logback 추가
- spring boot 플러그인 및 dependency 제거 및 spring-core 추가
- Gradle 빌드 인코딩 지정 (UTF-8)
- Gradle 캐싱 전략 지정 (캐싱하지 않음)
- 테스트코드 리팩토링 한 뒤 테스트하는 운영체제에 따라 종속되게 변경


### 2026-12-03
Java 21 구조로 변환 (최소 컴파일 version 21)
- 압축/해제 유틸 추가 (ZipUtils)
- 코드 5년만의 고도화 진행 (....)
- 기능 사용성 고도화
- README, DOCUMENTS UPDATE
