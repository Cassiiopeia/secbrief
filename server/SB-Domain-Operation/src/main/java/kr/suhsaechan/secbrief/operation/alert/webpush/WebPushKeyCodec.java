package kr.suhsaechan.secbrief.operation.alert.webpush;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * Web Push 키 변환 공통: base64url(패딩 없음) <-> 바이트, P-256 공개키 65바이트(0x04 || X || Y) <-> ECPublicKey, 개인키 32바이트 <-> ECPrivateKey
 */
public final class WebPushKeyCodec {

    // P-256 좌표·개인키 길이 (32바이트), 압축 안 한 공개키 길이 (1 + 32 + 32)
    static final int COORDINATE_LENGTH = 32;
    static final int UNCOMPRESSED_PUBLIC_KEY_LENGTH = 1 + 2 * COORDINATE_LENGTH;
    private static final byte UNCOMPRESSED_POINT_PREFIX = 0x04;
    private static final String CURVE_NAME = "secp256r1";
    private static final String KEY_ALGORITHM = "EC";

    private WebPushKeyCodec() {
    }

    public static String toBase64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** base64url(패딩 있어도 됨) > 바이트, 틀린 글자는 IllegalArgumentException */
    public static byte[] fromBase64Url(String text) {
        return Base64.getUrlDecoder().decode(text.strip().replace("=", ""));
    }

    public static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(KEY_ALGORITHM);
            generator.initialize(new ECGenParameterSpec(CURVE_NAME));
            return generator.generateKeyPair();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("P-256 key generation unavailable", exception);
        }
    }

    /** 공개키 > 65바이트 (0x04 || X || Y) */
    public static byte[] toUncompressedPublicKey(ECPublicKey publicKey) {
        byte[] encoded = new byte[UNCOMPRESSED_PUBLIC_KEY_LENGTH];
        encoded[0] = UNCOMPRESSED_POINT_PREFIX;
        writeFixedLength(publicKey.getW().getAffineX(), encoded, 1);
        writeFixedLength(publicKey.getW().getAffineY(), encoded, 1 + COORDINATE_LENGTH);
        return encoded;
    }

    /** 65바이트 공개키 > ECPublicKey (길이·앞머리·곡선 위 점이 아니면 IllegalArgumentException) */
    public static ECPublicKey toPublicKey(byte[] uncompressedPublicKey) {
        if (uncompressedPublicKey.length != UNCOMPRESSED_PUBLIC_KEY_LENGTH
                || uncompressedPublicKey[0] != UNCOMPRESSED_POINT_PREFIX) {
            throw new IllegalArgumentException("not an uncompressed P-256 public key");
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(uncompressedPublicKey, 1, 1 + COORDINATE_LENGTH));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(uncompressedPublicKey, 1 + COORDINATE_LENGTH,
                UNCOMPRESSED_PUBLIC_KEY_LENGTH));
        try {
            return (ECPublicKey) KeyFactory.getInstance(KEY_ALGORITHM)
                    .generatePublic(new ECPublicKeySpec(new ECPoint(x, y), curveParameters()));
        } catch (GeneralSecurityException exception) {
            throw new IllegalArgumentException("invalid P-256 public key", exception);
        }
    }

    /** 개인키 > 32바이트 */
    public static byte[] toRawPrivateKey(ECPrivateKey privateKey) {
        byte[] encoded = new byte[COORDINATE_LENGTH];
        writeFixedLength(privateKey.getS(), encoded, 0);
        return encoded;
    }

    public static ECPrivateKey toPrivateKey(byte[] rawPrivateKey) {
        try {
            return (ECPrivateKey) KeyFactory.getInstance(KEY_ALGORITHM)
                    .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, rawPrivateKey), curveParameters()));
        } catch (GeneralSecurityException exception) {
            throw new IllegalArgumentException("invalid P-256 private key", exception);
        }
    }

    private static ECParameterSpec curveParameters() throws GeneralSecurityException {
        AlgorithmParameters parameters = AlgorithmParameters.getInstance(KEY_ALGORITHM);
        parameters.init(new ECGenParameterSpec(CURVE_NAME));
        return parameters.getParameterSpec(ECParameterSpec.class);
    }

    // 부호 바이트를 떼고 앞을 0으로 채워 32바이트로
    private static void writeFixedLength(BigInteger value, byte[] target, int offset) {
        byte[] bytes = value.toByteArray();
        int copyLength = Math.min(bytes.length, COORDINATE_LENGTH);
        System.arraycopy(bytes, bytes.length - copyLength, target, offset + COORDINATE_LENGTH - copyLength, copyLength);
    }
}
