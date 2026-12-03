package sunghs.java.utils.image;

import sunghs.java.utils.exception.ImageTransformException;
import sunghs.java.utils.exception.JavaUtilsException;

import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;

/**
 * 이미지를 지정한 방향과 각도로 회전합니다.<br>
 * Rotates images by a specified angle and direction.
 */
public class ImageRotator {

    /**
     * 이미지 회전 방향을 지정합니다.<br>
     * Specifies the direction of image rotation.
     */
    public enum Direction {
        CLOCKWISE(1),
        COUNTERCLOCKWISE(-1);

        public final int direction;

        Direction(final int direction) {
            this.direction = direction;
        }
    }

    /**
     * 이미지 중심을 기준으로 회전하고 결과 전체가 들어가도록 캔버스를 확장합니다.<br>
     * Rotates around the image center and expands the canvas to contain the result.
     */
    public static BufferedImage rotate(BufferedImage image, Direction direction, int degree) {
        JavaUtilsException.requireNonNull(image, "image");
        JavaUtilsException.requireNonNull(direction, "direction");

        int width = image.getWidth();
        int height = image.getHeight();
        int angle = Math.floorMod(degree, 360) * direction.direction;
        boolean quadrantTurn = angle % 90 == 0;
        AffineTransform rotation = quadrantTurn
            ? AffineTransform.getQuadrantRotateInstance(angle / 90)
            : AffineTransform.getRotateInstance(Math.toRadians(angle));

        double sin = Math.abs(rotation.getShearY());
        double cos = Math.abs(rotation.getScaleX());
        int newWidth = (int) Math.ceil(width * cos + height * sin);
        int newHeight = (int) Math.ceil(height * cos + width * sin);

        AffineTransform transform = AffineTransform.getTranslateInstance(newWidth / 2.0, newHeight / 2.0);
        transform.concatenate(rotation);
        // 비직각 회전의 보간이 경계 픽셀까지 읽을 수 있도록 원본에 한 픽셀 테두리를 둡니다.
        // Add a one-pixel border so oblique rotation can sample across the source edges.
        int border = quadrantTurn ? 0 : 1;
        transform.translate(-width / 2.0 - border, -height / 2.0 - border);

        AffineTransformOp operation = new AffineTransformOp(transform, AffineTransformOp.TYPE_BILINEAR);
        return ImageFileUtils.transform(image, operation, newWidth, newHeight, border,
            ImageTransformException::rotationFailed);
    }
}
