package sunghs.java.utils.image;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 회전한 픽셀의 좌표와 파일 내용 기반 이미지 감지를 확인합니다.<br>
 * Covers rotation coordinates and content-based image detection.
 */
class ImageRotatorTest {

    /**
     * 비직각 회전에서도 픽셀 하나인 이미지가 투명하게 사라지지 않습니다.<br>
     * A one-pixel image remains visible after an oblique rotation.
     */
    @Test
    void retainsVisiblePixelWhenRotatingOnePixelImage() {
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xffad3257);

        var result = ImageRotator.rotate(image, ImageRotator.Direction.CLOCKWISE, 45);

        assertEquals(2, result.getWidth());
        assertEquals(2, result.getHeight());
        int[] pixels = result.getRGB(0, 0, 2, 2, null, 0, 2);
        assertTrue(java.util.Arrays.stream(pixels).anyMatch(pixel -> (pixel >>> 24) != 0));
    }

    /**
     * 양방향 90도 회전 후 표시한 픽셀이 올바른 위치에 놓이는지 확인합니다.<br>
     * Quarter turns place the marked pixel correctly in both directions.
     */
    @Test
    void rotatesSinglePixelInBothDirections() {
        var image = new BufferedImage(2, 3, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x80ad3257);
        var clockwise = ImageRotator.rotate(image, ImageRotator.Direction.CLOCKWISE, 90);
        var counter = ImageRotator.rotate(image, ImageRotator.Direction.COUNTERCLOCKWISE, 450);
        assertEquals(3, clockwise.getWidth());
        assertEquals(2, clockwise.getHeight());
        assertEquals(0x80ad3257, clockwise.getRGB(2, 0));
        assertEquals(0x80ad3257, counter.getRGB(0, 1));
        var tilted = ImageRotator.rotate(image, ImageRotator.Direction.CLOCKWISE, 45);
        assertEquals(4, tilted.getWidth());
        assertEquals(4, tilted.getHeight());
    }

    /**
     * 파일명 확장자와 관계없이 파일 내용으로 이미지 형식을 감지합니다.<br>
     * Image detection follows the bytes regardless of the filename suffix.
     */
    @Test
    void recognizesPngContentWithADifferentSuffix(@TempDir Path directory) throws IOException {
        Path image = directory.resolve("image.txt");
        assertTrue(ImageIO.write(new BufferedImage(2, 3, BufferedImage.TYPE_INT_ARGB), "png", image.toFile()));
        assertEquals(Optional.of(ImageFormats.PNG), ImageFormats.fromName(ImageFileUtils.getFormats(image.toFile())));
        assertEquals(3, ImageFileUtils.fileToBufferedImage(image.toFile()).getHeight());
        assertEquals(Optional.of(ImageFormats.JPEG), ImageFormats.fromName(".JpG"));
        Path fake = Files.writeString(directory.resolve("bad.png"), "plain text");
        assertNull(ImageFileUtils.getFormats(fake.toFile()));
    }
}
