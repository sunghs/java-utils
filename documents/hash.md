# 문자열 해시

UTF-8 문자열의 MD5 또는 SHA-256 다이제스트를 반환합니다.

## 사용 예시

```java
import sunghs.java.utils.cipher.HashCipher;

String sha256 = HashCipher.toSha256("abc");
// ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad
String md5 = HashCipher.toMd5("abc");
// 900150983cd24fb0d6963f7d28e17f72
```

## 동작과 제약

- 두 메서드 모두 소문자 16진수 문자열을 반환합니다. MD5 결과는 32자, SHA-256 결과는 64자입니다.
- MD5는 기존 포맷과 결과를 맞춰야 할 때 사용합니다. 비밀번호 저장에는 전용 비밀번호 해싱 방식이 필요합니다.
