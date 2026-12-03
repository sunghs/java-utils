package sunghs.java.utils.image;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.InvalidImageDimensionsException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 메모리에서 생성한 투명 이미지로 크기 조절을 확인합니다.<br>
 * Exercises image resizing with an in-memory transparent fixture.
 */
class ImageResizerTest {

    /**
     * 확대한 이미지가 요청한 크기와 원래의 투명 영역을 유지합니다.<br>
     * Upscaling keeps the requested size and an untouched transparent region.
     */
    @Test
    void retainsTransparencyWhenScaling() {
        var source = new BufferedImage(3, 3, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(0, 0, 0xff123456);
        var resizer = new ImageResizer();
        var result = resizer.resize(source, 9, 6);
        assertEquals(9, result.getWidth());
        assertEquals(6, result.getHeight());
        assertEquals(0, result.getRGB(8, 5) >>> 24);
        assertTrue((result.getRGB(0, 0) >>> 24) > 0);
        assertThrows(InvalidImageDimensionsException.class, () -> resizer.resize(source, 4, 0));
    }
}
