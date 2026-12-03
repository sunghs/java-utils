# 이미지 회전

이미지를 중심 기준으로 회전하고 결과에 맞춰 캔버스를 확장합니다.

## 사용 예시

```java
import java.io.File;
import javax.imageio.ImageIO;
import sunghs.java.utils.image.ImageRotator;

var source = ImageIO.read(new File("source.png"));
var rotated = ImageRotator.rotate(source, ImageRotator.Direction.CLOCKWISE, 45);
ImageIO.write(rotated, "png", new File("rotated.png"));
```

## 동작과 제약

- 방향은 `CLOCKWISE` 또는 `COUNTERCLOCKWISE`로 지정하고 각도는 정수 도 단위로 전달합니다. 각도는 360도를 기준으로 정규화합니다.
- 결과에는 회전한 이미지 전체가 들어가며 원본의 투명도를 유지합니다. 투명도를 파일에 보존하려면 PNG 같은 형식으로 저장합니다.
