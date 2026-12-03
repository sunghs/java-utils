# RSA

키 쌍을 생성하고 RSA-OAEP 또는 기존 PKCS#1 v1.5 형식으로 문자열을 처리합니다.

## 사용 예시

```java
import sunghs.java.utils.cipher.Rsa;

var keys = Rsa.generateKey(2048);
var sender = new Rsa(keys.getPublic());
var receiver = new Rsa(keys.getPrivate());

String encrypted = sender.encryptOaep("보고서");
String decrypted = receiver.decryptOaep(encrypted); // 보고서

String encodedPublicKey = Rsa.encodeKey(keys.getPublic());
var restoredPublicKey = Rsa.decodePublicKey(encodedPublicKey);
```

## 동작과 제약

- 암호화에는 공개 키, 복호화에는 개인 키를 사용합니다. `encodeKey`는 키를 Base64로 인코딩하며 공개 키는 `decodePublicKey`, 개인 키는 `decodePrivateKey`로 복원합니다. 인코딩한 개인 키도 보호해야 합니다.
- `encryptOaep`과 `decryptOaep`은 SHA-256과 MGF1-SHA-256을 사용합니다. 2048비트 키에서 평문 한도는 UTF-8 기준 190바이트입니다.
- 기존 PKCS#1 v1.5 데이터와 호환해야 할 때는 `encrypt`와 `decrypt`를 사용합니다.
