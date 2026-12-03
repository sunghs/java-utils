# AES-128

AES-GCM으로 문자열을 인증 암호화하고 기존 AES-CBC 데이터와 호환합니다.

## 사용 예시

```java
import sunghs.java.utils.cipher.Aes128;

var aes = new Aes128("0123456789abcdef"); // 예제용 키
String encrypted = aes.encryptGcm("보고서");
String decrypted = aes.decryptGcm(encrypted); // 보고서
```

## 동작과 제약

- 키는 UTF-8로 인코딩했을 때 정확히 16바이트여야 합니다. 실제 서비스에서는 키를 코드에 넣지 말고 안전하게 보관한 값을 전달합니다.
- `encryptGcm`은 호출할 때마다 새 nonce를 만들고 nonce, 암호문, 인증 태그를 Base64 문자열로 반환합니다. 암호문 변조나 잘못된 키로 인증에 실패하면 `DecryptionException`이 발생합니다.
- 기존 AES-CBC 데이터와 호환해야 할 때는 `encrypt`와 `decrypt`를 사용합니다. 새 데이터에는 `encryptGcm`과 `decryptGcm`을 사용합니다.
