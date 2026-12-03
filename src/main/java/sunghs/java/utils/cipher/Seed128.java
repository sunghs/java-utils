package sunghs.java.utils.cipher;

import sunghs.java.utils.exception.DecryptionException;
import sunghs.java.utils.exception.InvalidCipherKeyException;
import sunghs.java.utils.exception.JavaUtilsException;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import sunghs.java.utils.cipher.support.KisaSeedCbc;

/**
 * 기존 데이터와의 호환을 위해 원래의 고정 IV를 사용하는 SEED-128 CBC입니다.<br>
 * SEED-128 CBC with the original fixed IV for legacy interoperability.
 */
public class Seed128 {

    private static final int BLOCK_BYTES = 16;

    private static final byte[] INIT_VECTOR = {
        (byte) 0x26, (byte) 0x8d, (byte) 0x66, (byte) 0xa7, (byte) 0x35, (byte) 0xa8,
        (byte) 0x1a, (byte) 0x81, (byte) 0x6f, (byte) 0xba, (byte) 0xd9, (byte) 0xfa,
        (byte) 0x36, (byte) 0x16, (byte) 0x25, (byte) 0x01
    };

    private final byte[] key;

    /**
     * 원래 16자 키를 UTF-8로 인코딩한 뒤 앞의 16바이트를 사용합니다.<br>
     * Uses the first 16 UTF-8 bytes of the original 16-character key.
     */
    public Seed128(final String key) {
        if (key == null || key.isBlank() || key.length() != BLOCK_BYTES) {
            throw InvalidCipherKeyException.seed128();
        }

        this.key = Arrays.copyOf(key.getBytes(StandardCharsets.UTF_8), BLOCK_BYTES);
    }

    public String encrypt(final String str) {
        byte[] bytes = JavaUtilsException.requireNonNull(str, "str").getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder()
            .encodeToString(KisaSeedCbc.SEED_CBC_Encrypt(key, INIT_VECTOR, bytes, 0, bytes.length));
    }

    public String decrypt(final String str) {
        JavaUtilsException.requireNonNull(str, "str");
        byte[] bytes;

        try {
            bytes = Base64.getDecoder().decode(str);
        } catch (IllegalArgumentException e) {
            throw DecryptionException.invalidSeedCiphertext(e);
        }

        byte[] decrypted = KisaSeedCbc.SEED_CBC_Decrypt(key, INIT_VECTOR, bytes, 0, bytes.length);
        if (decrypted == null) {
            throw DecryptionException.invalidSeedCiphertext(null);
        }

        return new String(decrypted, StandardCharsets.UTF_8);
    }
}
