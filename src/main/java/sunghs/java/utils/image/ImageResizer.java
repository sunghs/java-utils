package sunghs.java.utils.image;

import sunghs.java.utils.exception.ImageTransformException;
import sunghs.java.utils.exception.InvalidImageDimensionsException;
import sunghs.java.utils.exception.JavaUtilsException;

import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;

/**
 * 바이큐빅 보간으로 이미지 크기를 조절합니다.<br>
 * Resizes an image with bicubic interpolation.
 */
public class ImageResizer {

    public static final int MAX_SCALE_SIZE = 10000;

    public BufferedImage resize(final BufferedImage image, int w, int h) {
        if (w < 1 || h < 1) {
            throw new InvalidImageDimensionsException();
        }
        JavaUtilsException.requireNonNull(image, "image");

        int width = Math.min(w, MAX_SCALE_SIZE);
        int height = Math.min(h, MAX_SCALE_SIZE);
        AffineTransform scale = AffineTransform.getScaleInstance(
            (double) width / image.getWidth(), (double) height / image.getHeight());
        AffineTransformOp operation = new AffineTransformOp(scale, AffineTransformOp.TYPE_BICUBIC);
        return ImageFileUtils.transform(image, operation, width, height, 0, ImageTransformException::resizeFailed);
    }
}
