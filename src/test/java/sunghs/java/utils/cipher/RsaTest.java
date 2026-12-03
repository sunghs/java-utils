package sunghs.java.utils.cipher;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import org.junit.jupiter.api.Test;
import sunghs.java.utils.exception.EncryptionException;
import sunghs.java.utils.exception.InvalidCipherKeyException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RSA 키 직렬화와 두 가지 암호화 형식을 확인합니다.<br>
 * Covers RSA key serialization and the two encryption formats.
 */
class RsaTest {

    /**
     * 공개 API로 저장된 키와 PKCS#1 암호문을 읽을 수 있습니다.<br>
     * Stored keys and PKCS#1 ciphertext can be read through the public API.
     */
    @Test
    void readsPkcs1CiphertextWithDecodedKeys() throws Exception {
        var keys = Rsa.generateKey(2048);
        var publicKey = Rsa.decodePublicKey(Rsa.encodeKey(keys.getPublic()));
        var privateKey = Rsa.decodePrivateKey(Rsa.encodeKey(keys.getPrivate()));
        var jdk = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        jdk.init(Cipher.ENCRYPT_MODE, publicKey);
        String message = "문서";
        String fixture = Base64.getEncoder().encodeToString(jdk.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        assertEquals(message, new Rsa(privateKey).decrypt(fixture));
        jdk.init(Cipher.DECRYPT_MODE, privateKey);
        byte[] encrypted = Base64.getDecoder().decode(new Rsa(publicKey).encrypt(message));
        assertEquals(message, new String(jdk.doFinal(encrypted), StandardCharsets.UTF_8));
    }

    /**
     * OAEP는 2048비트 키와 SHA-256 조합의 최대 길이를 허용하고 더 긴 입력은 거부합니다.<br>
     * OAEP accepts the SHA-256 boundary for a 2048-bit key and rejects larger inputs.
     */
    @Test
    void enforcesOaepMessageSize() throws Exception {
        var keys = Rsa.generateKey(2048);
        var encryptor = new Rsa(keys.getPublic());
        var decryptor = new Rsa(keys.getPrivate());
        String limit = "x".repeat(190);
        assertEquals(limit, decryptor.decryptOaep(encryptor.encryptOaep(limit)));
        EncryptionException failure = assertThrows(EncryptionException.class, () -> encryptor.encryptOaep(limit + "x"));
        assertEquals("cipher.encrypt.failed", failure.getCode());
        assertInstanceOf(IllegalBlockSizeException.class, failure.getCause());
        assertThrows(InvalidCipherKeyException.class, () -> decryptor.encryptOaep(limit));
    }
}
