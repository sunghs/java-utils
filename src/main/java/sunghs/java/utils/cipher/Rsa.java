package sunghs.java.utils.cipher;

import sunghs.java.utils.exception.DecryptionException;
import sunghs.java.utils.exception.EncryptionException;
import sunghs.java.utils.exception.InvalidCipherKeyException;
import sunghs.java.utils.exception.JavaUtilsException;
import sunghs.java.utils.exception.RsaKeyException;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.ProviderException;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

/**
 * RSA 키 직렬화와 PKCS#1 v1.5 또는 OAEP 방식의 암호화를 제공합니다.<br>
 * RSA key serialization and encryption using PKCS#1 v1.5 or OAEP.
 */
public class Rsa {

    private static final String ALGORITHM = "RSA";
    private static final String PKCS1 = "RSA/ECB/PKCS1Padding";
    private static final String OAEP = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding";
    private static final OAEPParameterSpec OAEP_PARAMETERS = new OAEPParameterSpec(
        "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private final Key key;

    public Rsa(final Key key) {
        if (!(key instanceof PublicKey || key instanceof PrivateKey)) {
            throw InvalidCipherKeyException.rsaKeyType();
        }

        this.key = key;
    }

    public static String encodeKey(final Key key) {
        byte[] encoded = JavaUtilsException.requireNonNull(key, "key").getEncoded();
        if (encoded == null) {
            throw RsaKeyException.encodingUnavailable();
        }

        return Base64.getEncoder()
            .encodeToString(encoded);
    }

    public static PrivateKey decodePrivateKey(final String encodedKey) {
        try {
            return KeyFactory.getInstance(ALGORITHM)
                .generatePrivate(new PKCS8EncodedKeySpec(decodeKey(encodedKey)));
        } catch (InvalidKeySpecException e) {
            return null;
        } catch (NoSuchAlgorithmException | ProviderException e) {
            throw RsaKeyException.decodingFailed(e);
        }
    }

    public static PublicKey decodePublicKey(final String encodedKey) {
        try {
            return KeyFactory.getInstance(ALGORITHM)
                .generatePublic(new X509EncodedKeySpec(decodeKey(encodedKey)));
        } catch (InvalidKeySpecException e) {
            return null;
        } catch (NoSuchAlgorithmException | ProviderException e) {
            throw RsaKeyException.decodingFailed(e);
        }
    }

    public static KeyPair generateKey(int size) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(ALGORITHM);
            generator.initialize(size);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException | IllegalArgumentException | ProviderException e) {
            throw RsaKeyException.generationFailed(e);
        }
    }

    public String encrypt(final String str) {
        return encrypt(str, PKCS1);
    }

    public String decrypt(final String str) {
        return decrypt(str, PKCS1);
    }

    public String encryptOaep(final String str) {
        return encrypt(str, OAEP);
    }

    public String decryptOaep(final String str) {
        return decrypt(str, OAEP);
    }

    private String encrypt(String str, String transformation) {
        if (!(key instanceof PublicKey)) {
            throw InvalidCipherKeyException.rsaPublicKeyRequired();
        }

        byte[] plaintext = JavaUtilsException.requireNonNull(str, "str").getBytes(StandardCharsets.UTF_8);

        try {
            Cipher cipher = initCipher(Cipher.ENCRYPT_MODE, transformation);
            return Base64.getEncoder()
                .encodeToString(cipher.doFinal(plaintext));
        } catch (GeneralSecurityException | ProviderException e) {
            throw new EncryptionException(e, transformation);
        }
    }

    private String decrypt(String str, String transformation) {
        if (!(key instanceof PrivateKey)) {
            throw InvalidCipherKeyException.rsaPrivateKeyRequired();
        }

        JavaUtilsException.requireNonNull(str, "str");

        try {
            Cipher cipher = initCipher(Cipher.DECRYPT_MODE, transformation);
            return new String(cipher.doFinal(Base64.getDecoder().decode(str)), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException | ProviderException e) {
            throw DecryptionException.failed(e, transformation);
        }
    }

    private Cipher initCipher(int mode, String transformation) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(transformation);
        if (OAEP.equals(transformation)) {
            cipher.init(mode, key, OAEP_PARAMETERS);
        } else {
            cipher.init(mode, key);
        }
        return cipher;
    }

    private static byte[] decodeKey(String encodedKey) {
        JavaUtilsException.requireNonNull(encodedKey, "encodedKey");

        try {
            return Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException e) {
            throw RsaKeyException.decodingFailed(e);
        }
    }
}
