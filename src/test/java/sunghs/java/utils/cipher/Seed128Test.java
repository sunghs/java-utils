package sunghs.java.utils.cipher;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.DecryptionException;
import sunghs.java.utils.exception.InvalidCipherKeyException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SEED 암복호화 왕복과 잘못된 입력 처리를 확인합니다.<br>
 * Covers SEED text round trips and malformed inputs.
 */
class Seed128Test {

    /**
     * 빈 입력과 UTF-8 입력이 암호화와 복호화를 거친 뒤에도 보존됩니다.<br>
     * Empty and UTF-8 input survive encryption and decryption.
     */
    @Test
    void roundTripsTextAndEmptyInput() {
        var seed = new Seed128("1234567890123456");
        for (String text : new String[]{"", "SEED 한글"}) {
            assertEquals(text, seed.decrypt(seed.encrypt(text)));
        }
    }

    /**
     * 잘못된 키, 암호문 길이, 패딩을 거부합니다.<br>
     * Invalid keys, ciphertext size, and padding are rejected.
     */
    @Test
    void rejectsInvalidKeyAndPadding() {
        var seed = new Seed128("1234567890123456");
        assertThrows(InvalidCipherKeyException.class, () -> new Seed128("too-short"));
        assertThrows(InvalidCipherKeyException.class, () -> new Seed128("a".repeat(17)));
        assertThrows(DecryptionException.class, () -> seed.decrypt("YQ=="));
        byte[] ciphertext = Base64.getDecoder().decode(seed.encrypt("X".repeat(16)));
        ciphertext[14] ^= 1;
        assertThrows(DecryptionException.class,
            () -> seed.decrypt(Base64.getEncoder().encodeToString(ciphertext)));
    }
}
