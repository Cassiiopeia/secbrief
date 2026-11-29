package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Web Push 내용 암호화 (RFC 8291, aes128gcm 한 묶음): 브라우저 공개키·인증값 > ECDH > HKDF(CEK 16바이트, NONCE 12바이트) > AES-128-GCM
 * 결과: salt(16) || 묶음 크기(4) || 공개키 길이(1) || 보내는 쪽 임시 공개키(65) || 암호문
 */
public final class WebPushPayloadEncryptor {

    // 묶음 크기 (4096바이트: 한 묶음에 다 들어가는 크기만 보냄), salt 길이, 태그 길이 (비트)
    static final int RECORD_SIZE = 4096;
    static final int SALT_LENGTH = 16;
    private static final int GCM_TAG_BITS = 128;
    // 평문 상한: 묶음 크기 - 태그 16바이트 - 끝 표시 1바이트
    public static final int MAXIMUM_PLAINTEXT_LENGTH = RECORD_SIZE - 16 - 1;
    private static final int CONTENT_KEY_LENGTH = 16;
    private static final int NONCE_LENGTH = 12;
    // 마지막 묶음 끝 표시 (RFC 8188)
    private static final byte LAST_RECORD_DELIMITER = 0x02;
    private static final byte[] KEY_INFO_PREFIX = "WebPush: info\0".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] CONTENT_KEY_INFO = "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] NONCE_INFO = "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII);
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private WebPushPayloadEncryptor() {
    }

    /** 매번 새 salt·임시 키 쌍 */
    public static byte[] encrypt(byte[] plaintext, byte[] userAgentPublicKey, byte[] authSecret) {
        byte[] salt = new byte[SALT_LENGTH];
        SECURE_RANDOM.nextBytes(salt);
        return encrypt(plaintext, userAgentPublicKey, authSecret, salt, WebPushKeyCodec.generateKeyPair());
    }

    // salt·임시 키 쌍을 정해 두는 테스트용 (RFC 8291 부록 A 예시 값)
    static byte[] encrypt(byte[] plaintext, byte[] userAgentPublicKey, byte[] authSecret, byte[] salt,
                          KeyPair applicationServerKeyPair) {
        if (plaintext.length > MAXIMUM_PLAINTEXT_LENGTH) {
            throw new IllegalArgumentException("web push payload too large");
        }
        try {
            byte[] applicationServerPublicKey =
                    WebPushKeyCodec.toUncompressedPublicKey((ECPublicKey) applicationServerKeyPair.getPublic());
            // 공유 비밀 (보내는 쪽 임시 개인키 <-> 브라우저 공개키)
            KeyAgreement keyAgreement = KeyAgreement.getInstance("ECDH");
            keyAgreement.init(applicationServerKeyPair.getPrivate());
            keyAgreement.doPhase(WebPushKeyCodec.toPublicKey(userAgentPublicKey), true);
            byte[] sharedSecret = keyAgreement.generateSecret();

            // 입력 키: HKDF(salt=인증값, IKM=공유 비밀, info="WebPush: info\0" || 브라우저 공개키 || 보내는 쪽 공개키)
            byte[] keyInfo = concatenate(KEY_INFO_PREFIX, userAgentPublicKey, applicationServerPublicKey);
            byte[] inputKeyingMaterial = expandFirstBlock(hmac(authSecret, sharedSecret), keyInfo, 32);
            // 내용 키·NONCE: HKDF(salt, 입력 키)
            byte[] pseudoRandomKey = hmac(salt, inputKeyingMaterial);
            byte[] contentKey = expandFirstBlock(pseudoRandomKey, CONTENT_KEY_INFO, CONTENT_KEY_LENGTH);
            byte[] nonce = expandFirstBlock(pseudoRandomKey, NONCE_INFO, NONCE_LENGTH);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(contentKey, "AES"), new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(concatenate(plaintext, new byte[] {LAST_RECORD_DELIMITER}));

            return ByteBuffer.allocate(SALT_LENGTH + 4 + 1 + applicationServerPublicKey.length + ciphertext.length)
                    .put(salt)
                    .putInt(RECORD_SIZE)
                    .put((byte) applicationServerPublicKey.length)
                    .put(applicationServerPublicKey)
                    .put(ciphertext)
                    .array();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("web push encryption failed", exception);
        }
    }

    private static byte[] hmac(byte[] key, byte[] message) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
        return mac.doFinal(message);
    }

    // HKDF 확장 첫 블록 (T(1) = HMAC(PRK, info || 0x01)): 32바이트 이하만 필요해 첫 블록으로 충분
    private static byte[] expandFirstBlock(byte[] pseudoRandomKey, byte[] info, int length) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(pseudoRandomKey, concatenate(info, new byte[] {0x01})), length);
    }

    private static byte[] concatenate(byte[]... parts) {
        int totalLength = 0;
        for (byte[] part : parts) {
            totalLength += part.length;
        }
        ByteBuffer buffer = ByteBuffer.allocate(totalLength);
        for (byte[] part : parts) {
            buffer.put(part);
        }
        return buffer.array();
    }
}
