# SEED-128

기존 SEED-CBC 형식의 문자열을 암호화하고 복호화합니다.

## 사용 예시

```java
import sunghs.java.utils.cipher.Seed128;

var seed = new Seed128("0123456789abcdef"); // 예제용 키
String encrypted = seed.encrypt("보고서");
String decrypted = seed.decrypt(encrypted); // 보고서
```

## 동작과 제약

- 키는 비어 있지 않은 16자 문자열이어야 합니다. 호환성을 위해 UTF-8로 인코딩한 키의 앞 16바이트를 사용하므로, 상대 시스템과 동일한 키 바이트가 필요하면 ASCII 16자를 사용합니다.
- `encrypt`는 Base64 문자열을 반환합니다. `decrypt`는 Base64로 인코딩된 암호문을 받아 평문을 반환하며, 잘못된 입력에는 `DecryptionException`이 발생합니다.
- 기존 형식 호환을 위해 고정 IV를 사용합니다. 새 데이터에 인증 암호화가 필요하면 [AES-GCM](aes.md)을 사용합니다.
