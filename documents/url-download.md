# URL 단일 다운로드

URL의 내용을 파일로 저장하고 기록한 바이트 수를 반환합니다.

## 사용 예시

```java
import sunghs.java.utils.file.UrlResourceDownloader;

var downloader = new UrlResourceDownloader("report.pdf");
long savedBytes = downloader.downloadOrThrow("https://example.com/report.pdf");

var limited = new UrlResourceDownloader("preview.bin", 1024);
long previewBytes = limited.downloadOrThrow("https://example.com/report.pdf");
```

## 동작과 제약

- 예제의 URL을 다운로드할 실제 파일 주소로 바꿔서 실행합니다.
- 바이트 한도를 생략하면 전체 내용을 저장합니다. 한도를 지정하면 해당 크기까지만 읽습니다.
- 전송이 완료되면 대상 파일을 교체합니다. 실패하면 기존 파일을 보존합니다. 서버가 알려준 길이보다 전송이 일찍 끝나면 `IncompleteDownloadException`이 발생할 수 있습니다.
- `downloadOrThrow`는 성공 시 저장한 바이트 수를 반환하고 실패를 호출자에게 전달합니다. `download`는 실패를 로그에 기록합니다.
