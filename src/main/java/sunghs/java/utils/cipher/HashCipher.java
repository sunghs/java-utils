package sunghs.java.utils.cipher;

import sunghs.java.utils.exception.DigestUnavailableException;
import sunghs.java.utils.exception.JavaUtilsException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.ProviderException;

/**
 * UTF-8 문자열의 해시를 소문자 16진수로 반환합니다.<br>
 * Computes lowercase hexadecimal digests of UTF-8 strings.
 */
public class HashCipher {

    private static final String HEX = "0123456789abcdef";

    /**
     * 호환성을 위해 MD5 해시를 계산합니다.<br>
     * Computes an MD5 digest for interoperability.
     */
    public static String toMd5(final String str) {
        return digest("MD5", str);
    }

    public static String toSha256(final String str) {
        return digest("SHA-256", str);
    }

    private static String digest(String algorithm, String str) {
        JavaUtilsException.requireNonNull(str, "str");

        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] hash = digest.digest(str.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                result.append(HEX.charAt((value & 0xff) >>> 4));
                result.append(HEX.charAt(value & 0x0f));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException | ProviderException e) {
            throw new DigestUnavailableException(e, algorithm);
        }
    }
}
