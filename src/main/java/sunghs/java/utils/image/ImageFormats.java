package sunghs.java.utils.image;

import java.util.Locale;
import java.util.Optional;

/**
 * 지원하는 이미지 형식과 대표 파일 확장자를 정의합니다.<br>
 * Defines the supported image formats and their canonical file extensions.
 */
public enum ImageFormats {

    JPEG("jpg"),
    BMP("bmp"),
    GIF("gif"),
    PNG("png"),
    TIFF("tiff"),
    WBMP("wbmp");

    public final String name;

    ImageFormats(String name) {
        this.name = name;
    }

    /**
     * 이미지 리더가 반환한 형식 이름이나 파일 확장자를 해당 열거형 값으로 해석합니다.<br>
     * Resolves a format name reported by an image reader or a file extension.
     */
    public static Optional<ImageFormats> fromName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        if (normalized.startsWith(".")) {
            normalized = normalized.substring(1);
        }
        if (normalized.equals("tif")) {
            return Optional.of(TIFF);
        }

        for (ImageFormats format : values()) {
            if (format.name.equals(normalized) || format.name().equalsIgnoreCase(normalized)) {
                return Optional.of(format);
            }
        }
        return Optional.empty();
    }
}
