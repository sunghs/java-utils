package sunghs.java.utils.convert;

import sunghs.java.utils.exception.InvalidBinaryInputException;
import sunghs.java.utils.exception.JavaUtilsException;

/**
 * 각 바이트의 하위 1~8비트를 인코딩합니다. 기본값인 8비트는 정보 손실 없이 변환합니다.<br>
 * Encodes the low 1 to 8 bits of each byte. The default width of 8 is lossless.
 */
public class BinaryConverter {

    private final int bitCount;

    public BinaryConverter() {
        this(Byte.SIZE);
    }

    public BinaryConverter(int bitCount) {
        if (bitCount < 1 || bitCount > Byte.SIZE) {
            throw InvalidBinaryInputException.invalidWidth();
        }

        this.bitCount = bitCount;
    }

    public String convertBinaryToString(final byte[] bytes) {
        int length = JavaUtilsException.requireNonNull(bytes, "bytes").length;
        if (length > Integer.MAX_VALUE / bitCount) {
            throw InvalidBinaryInputException.outputTooLong();
        }

        StringBuilder result = new StringBuilder(length * bitCount);
        for (byte value : bytes) {
            for (int bit = bitCount - 1; bit >= 0; bit--) {
                result.append((value >>> bit) & 1);
            }
        }

        return result.toString();
    }

    public byte[] convertStringToBinary(final String byteStrings) {
        JavaUtilsException.requireNonNull(byteStrings, "byteStrings");
        if (byteStrings.length() % bitCount != 0) {
            throw InvalidBinaryInputException.invalidLength();
        }

        byte[] result = new byte[byteStrings.length() / bitCount];
        int offset = 0;
        for (int index = 0; index < result.length; index++) {
            int value = 0;
            for (int bit = 0; bit < bitCount; bit++) {
                char digit = byteStrings.charAt(offset++);
                if (digit != '0' && digit != '1') {
                    throw InvalidBinaryInputException.invalidDigit(offset - 1);
                }
                value = (value << 1) | (digit - '0');
            }
            result[index] = (byte) value;
        }

        return result;
    }
}
