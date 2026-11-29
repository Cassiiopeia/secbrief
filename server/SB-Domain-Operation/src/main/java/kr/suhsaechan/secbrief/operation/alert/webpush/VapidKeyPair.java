package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

/**
 * 서버 신원 키 (VAPID, P-256): 공개키 65바이트·개인키 32바이트의 base64url
 * 공개키는 브라우저 구독(applicationServerKey)에, 개인키는 발송 서명에 씀. 바꾸면 기존 구독은 다시 등록해야 함
 */
public record VapidKeyPair(String publicKeyBase64Url, String privateKeyBase64Url) {

    public static VapidKeyPair generate() {
        KeyPair keyPair = WebPushKeyCodec.generateKeyPair();
        return new VapidKeyPair(
                WebPushKeyCodec.toBase64Url(WebPushKeyCodec.toUncompressedPublicKey((ECPublicKey) keyPair.getPublic())),
                WebPushKeyCodec.toBase64Url(WebPushKeyCodec.toRawPrivateKey((ECPrivateKey) keyPair.getPrivate())));
    }

    /** 저장 값 "공개키.개인키" > 키 쌍 (형식이 틀리면 IllegalArgumentException) */
    public static VapidKeyPair fromStoredValue(String storedValue) {
        String[] parts = storedValue.strip().split("\\.");
        if (parts.length != 2) {
            throw new IllegalArgumentException("vapid key pair must be public.private");
        }
        VapidKeyPair keyPair = new VapidKeyPair(parts[0], parts[1]);
        // 읽을 수 있는 키인지 바로 확인
        keyPair.toPublicKey();
        keyPair.toPrivateKey();
        return keyPair;
    }

    public String toStoredValue() {
        return publicKeyBase64Url + "." + privateKeyBase64Url;
    }

    public ECPublicKey toPublicKey() {
        return WebPushKeyCodec.toPublicKey(WebPushKeyCodec.fromBase64Url(publicKeyBase64Url));
    }

    public ECPrivateKey toPrivateKey() {
        return WebPushKeyCodec.toPrivateKey(WebPushKeyCodec.fromBase64Url(privateKeyBase64Url));
    }

    // 개인키가 로그·화면에 새지 않게 공개키만
    @Override
    public String toString() {
        return "VapidKeyPair[publicKey=" + publicKeyBase64Url + "]";
    }
}
