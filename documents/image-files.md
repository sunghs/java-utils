# 이미지 읽기와 형식 확인

파일 내용에서 이미지 형식을 식별하고 `BufferedImage`로 읽습니다.

## 사용 예시

```java
import java.io.File;
import sunghs.java.utils.image.ImageFileUtils;
import sunghs.java.utils.image.ImageFormats;

var file = new File("photo.jpg");
var image = ImageFileUtils.fileToBufferedImage(file);
String detected = ImageFileUtils.getFormats(file);
var format = ImageFormats.fromName(detected);
var fromExtension = ImageFormats.fromName(".JPG"); // Optional[JPEG]
```

## 동작과 제약

- `getFormats`는 파일 확장자 대신 콘텐츠를 검사합니다. 파일을 읽을 수 없거나 지원하는 이미지 리더가 없으면 읽기와 형식 확인 메서드는 `null`을 반환합니다.
- `ImageFormats.fromName`은 대소문자를 구분하지 않고 일반 형식 이름과 확장자를 해석합니다. 일치하는 형식이 없으면 `Optional.empty()`를 반환합니다.
