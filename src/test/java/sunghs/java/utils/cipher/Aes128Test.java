package sunghs.java.utils.cipher;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.DecryptionException;
import sunghs.java.utils.exception.InvalidCipherKeyException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 기존 AES 암호문과의 호환성과 인증 암호화를 확인합니다.<br>
 * Covers legacy AES compatibility and authenticated encryption.
 */
class Aes128Test {

    /**
     * 기존 CBC 형식은 이미 저장된 암호문과 호환됩니다.<br>
     * The existing CBC wire format stays compatible with stored ciphertext.
     */
    @Test
    void decryptsLegacyCiphertext() throws Exception {
        var aes = new Aes128("1234567890123456");
        String payload = "hello";
        var cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        byte[] key = "1234567890123456".getBytes(StandardCharsets.UTF_8);
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(key));
        String legacy = Base64.getEncoder().encodeToString(cipher.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        assertEquals(payload, aes.decrypt(legacy));
        assertEquals(legacy, aes.encrypt(payload));
    }

    /**
     * GCM은 매번 새 논스를 생성하고 암호문 변경을 감지합니다.<br>
     * GCM generates fresh nonces and detects ciphertext changes.
     */
    @Test
    void authenticatesUnicodePayload() throws Exception {
        var aes = new Aes128("가나다라마a");
        String token = aes.encryptGcm("비밀");
        assertEquals("비밀", aes.decryptGcm(token));
        assertNotEquals(token, aes.encryptGcm("비밀"));
        byte[] bytes = Base64.getDecoder().decode(token);
        bytes[bytes.length - 1] ^= 1;
        DecryptionException failure = assertThrows(DecryptionException.class,
            () -> aes.decryptGcm(Base64.getEncoder().encodeToString(bytes)));
        assertEquals("cipher.decrypt.failed", failure.getCode());
        assertEquals("AES-GCM decryption failed", failure.getMessage());
        assertInstanceOf(AEADBadTagException.class, failure.getCause());
        assertThrows(InvalidCipherKeyException.class, () -> new Aes128("short"));
    }
}
