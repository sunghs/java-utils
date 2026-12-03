# URL 일괄 다운로드와 병합

번호가 붙은 URL들을 병렬 다운로드하고 파일의 바이트를 순서대로 연결합니다.

## 사용 예시

```java
import sunghs.java.utils.file.UrlMultiResourceDownloader;
import sunghs.java.utils.file.UrlMultiResourceDownloader.UrlMultiResourceContext;

var downloader = new UrlMultiResourceDownloader(4);
downloader.setUrlMultiResourceContext(UrlMultiResourceContext.builder()
    .beforeUrl("https://example.com/parts/part-")
    .afterUrl(".bin")
    .format("%03d")
    .start(1)
    .end(3)
    .downloadPath("downloads")
    .build());

var failed = downloader.download();
if (failed.isEmpty()) {
    var combined = downloader.merge("bin"); // downloads/output.bin
}
```

## 동작과 제약

- 예제의 URL 접두사를 번호가 붙은 실제 리소스 주소에 맞게 바꿔서 실행합니다.
- 위 예제는 URL의 번호 `001`~`003`을 요청하고 파일을 `1.bin`~`3.bin`으로 저장합니다. `start`와 `end`는 둘 다 포함됩니다. 번호 형식을 생략하면 일반 정수를 사용합니다.
- `download`는 실패한 URL을 번호순으로 반환합니다. 같은 인스턴스로 다시 실행할 수 있으며 호출할 때 설정된 범위를 다시 처리합니다.
- `merge`는 해당 확장자의 일반 파일을 바이트 단위로 연결합니다. 숫자 파일명부터 숫자순으로 읽고, 나머지는 이름순으로 읽습니다. 결과 파일은 병합 입력에서 제외됩니다. 독립적으로 인코딩된 미디어 파일을 재인코딩하는 작업에는 별도 도구가 필요합니다.
