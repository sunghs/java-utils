package sunghs.java.utils.convert;

import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.InvalidBinaryInputException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 비트 순서, 바이트 값 전체의 변환, 입력 검증을 확인합니다.<br>
 * Verifies bit ordering, byte coverage, and input validation.
 */
class BinaryConverterTests {

    /**
     * 8비트 폭으로 가능한 모든 바이트 값을 보존합니다.<br>
     * An eight-bit width retains every possible byte value.
     */
    @Test
    void preservesAllBytePatterns() {
        byte[] allBytes = new byte[256];
        for (int index = 0; index < allBytes.length; index++) {
            allBytes[index] = (byte) index;
        }
        var converter = new BinaryConverter();
        assertArrayEquals(allBytes, converter.convertStringToBinary(converter.convertBinaryToString(allBytes)));
        assertEquals("10000001", converter.convertBinaryToString(new byte[]{(byte) 129}));
        assertArrayEquals(new byte[0], converter.convertStringToBinary(""));
    }

    /**
     * 폭이 좁으면 상위 비트를 제외하고 잘못된 입력을 거부합니다.<br>
     * A narrower width masks high bits and rejects malformed input.
     */
    @Test
    void masksHighBitsAndChecksInput() {
        var converter = new BinaryConverter(4);
        assertEquals("00111111", converter.convertBinaryToString(new byte[]{19, -1}));
        assertArrayEquals(new byte[]{3, 15}, converter.convertStringToBinary("00111111"));
        assertThrows(InvalidBinaryInputException.class, () -> converter.convertStringToBinary("100"));
        InvalidBinaryInputException failure = assertThrows(InvalidBinaryInputException.class, () -> converter.convertStringToBinary("10x1"));
        assertEquals("binary.digit.invalid", failure.getCode());
        assertEquals("Invalid binary digit at index 2", failure.getMessage());
        assertThrows(InvalidBinaryInputException.class, () -> new BinaryConverter(0));
        assertThrows(InvalidBinaryInputException.class, () -> new BinaryConverter(9));
    }
}
