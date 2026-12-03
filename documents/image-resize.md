# 이미지 크기 조절

이미지를 지정한 픽셀 너비와 높이로 조절합니다.

## 사용 예시

```java
import java.io.File;
import javax.imageio.ImageIO;
import sunghs.java.utils.image.ImageResizer;

var source = ImageIO.read(new File("source.png"));
var resized = new ImageResizer().resize(source, 640, 480);
ImageIO.write(resized, "png", new File("resized.png"));
```

## 동작과 제약

- 너비와 높이를 각각 지정합니다. 종횡비를 유지하려면 원본 비율로 목표 크기를 계산해 전달합니다.
- 각 축은 최소 1픽셀이며 최대 10,000픽셀로 제한됩니다. 크기 조절은 바이큐빅 보간을 사용하며 투명도를 유지합니다. 저장 형식도 투명도를 지원해야 합니다.
