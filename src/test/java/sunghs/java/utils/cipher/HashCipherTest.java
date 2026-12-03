package sunghs.java.utils.cipher;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 해시 인코딩과 UTF-8 입력 처리를 확인합니다.<br>
 * Verifies digest encoding and UTF-8 input.
 */
class HashCipherTest {

    /**
     * 여러 언어가 섞인 문자열의 해시가 두 메서드 모두 JDK 결과와 일치합니다.<br>
     * Both digest methods match the JDK for a multilingual string.
     */
    @Test
    void encodesDigestsInLowercaseHex() throws Exception {
        String input = "문자열 🔑";
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(bytes)), HashCipher.toMd5(input));
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
            HashCipher.toSha256(input));
    }
}
