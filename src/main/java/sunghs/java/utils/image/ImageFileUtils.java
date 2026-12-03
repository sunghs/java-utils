package sunghs.java.utils.image;

import sunghs.java.utils.exception.ImageTransformException;
import sunghs.java.utils.exception.JavaUtilsException;

import lombok.extern.slf4j.Slf4j;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.function.Function;

/**
 * 이미지 파일을 읽고 파일 내용으로 형식을 감지합니다.<br>
 * Reads images and detects their format from the file contents.
 */
@Slf4j
public class ImageFileUtils {

    public static BufferedImage fileToBufferedImage(final File file) {
        if (file == null) {
            return null;
        }

        try {
            return ImageIO.read(file);
        } catch (IOException | RuntimeException e) {
            log.error(JavaUtilsException.message("image.read.failed"), e);
            return null;
        }
    }

    /**
     * 이미지 리더가 확인한 형식 이름을 반환합니다. 감지할 수 없으면 null을 반환합니다.<br>
     * Returns the reader's format name, or null when the format cannot be detected.
     */
    public static String getFormats(final File file) {
        if (file == null) {
            return null;
        }

        try (ImageInputStream input = ImageIO.createImageInputStream(file)) {
            if (input == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();

            try {
                return reader.getFormatName();
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            log.error(JavaUtilsException.message("image.format.failed"), e);
            return null;
        }
    }

    static BufferedImage transform(BufferedImage image, AffineTransformOp operation,
                                   int width, int height, int border,
                                   Function<RuntimeException, ImageTransformException> failure) {
        try {
            if (operation.getTransform().isIdentity() && width == image.getWidth() && height == image.getHeight()) {
                WritableRaster copy = image.getRaster().createCompatibleWritableRaster(width, height);
                image.copyData(copy);
                return new BufferedImage(image.getColorModel(), copy, image.isAlphaPremultiplied(), null);
            }

            BufferedImage source = toTransformSource(image, border);
            return operation.filter(source, new BufferedImage(width, height, source.getType()));
        } catch (RuntimeException e) {
            throw failure.apply(e);
        }
    }

    private static BufferedImage toTransformSource(BufferedImage source, int border) {
        int type = source.getType();
        boolean needsConversion = type == BufferedImage.TYPE_CUSTOM || source.getColorModel() instanceof IndexColorModel;
        if (border == 0 && !needsConversion) {
            return source;
        }

        if (border != 0 && source.getColorModel().hasAlpha()) {
            type = BufferedImage.TYPE_INT_ARGB_PRE;
        } else if (needsConversion) {
            type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        }
        BufferedImage converted = new BufferedImage(source.getWidth() + border * 2,
            source.getHeight() + border * 2, type);
        Graphics2D graphics = converted.createGraphics();

        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(source, border, border, null);
        } finally {
            graphics.dispose();
        }
        return converted;
    }
}
