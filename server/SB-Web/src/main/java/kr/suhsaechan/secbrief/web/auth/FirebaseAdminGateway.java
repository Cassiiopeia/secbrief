package kr.suhsaechan.secbrief.web.auth;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import kr.suhsaechan.secbrief.application.account.FirebaseUserRemover;
import kr.suhsaechan.secbrief.application.account.KakaoLoginReadiness;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.account.KakaoFirebaseUid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/**
 * Firebase Admin SDK 창구 (서비스 계정): 카카오 커스텀 토큰 발급, 사용자 삭제
 * 서비스 계정이 없거나 읽지 못하면 두 기능만 꺼짐 (서버는 뜸). 키 값은 로그에 남기지 않음
 */
@Slf4j
@Component
public class FirebaseAdminGateway implements FirebaseUserRemover, KakaoLoginReadiness, DisposableBean {

    // Firebase 호출 연결·읽기 상한 (10초)
    static final int CALL_TIMEOUT_MILLISECONDS = 10_000;

    private final Optional<FirebaseApp> firebaseApp;
    private final KakaoAuthProperties kakaoAuthProperties;

    public FirebaseAdminGateway(FirebaseAuthProperties properties, KakaoAuthProperties kakaoAuthProperties) {
        this.firebaseApp = initialize(properties);
        this.kakaoAuthProperties = kakaoAuthProperties;
    }

    /** Firebase 사용자 삭제·커스텀 토큰이 가능한지 */
    @Override
    public boolean isConfigured() {
        return firebaseApp.isPresent();
    }

    /** 카카오 로그인 설정이 모두 있는지: 네이티브 앱 키, 서비스 계정 */
    @Override
    public boolean isKakaoLoginConfigured() {
        return isConfigured() && kakaoAuthProperties.hasNativeAppKey();
    }

    /** 카카오 회원 > Firebase 커스텀 토큰 (uid kakao:<회원번호>, claim provider=KAKAO, 사진이 있으면 profileImageUrl) */
    public String createKakaoCustomToken(KakaoMember kakaoMember) {
        try {
            return requireAuth().createCustomToken(KakaoFirebaseUid.of(kakaoMember.memberId()), toKakaoClaims(kakaoMember));
        } catch (FirebaseAuthException exception) {
            throw new IllegalStateException("custom token failed", exception);
        }
    }

    static Map<String, Object> toKakaoClaims(KakaoMember kakaoMember) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(FirebaseIdTokenVerifier.CLAIM_CUSTOM_PROVIDER, AccountProvider.KAKAO.name());
        if (kakaoMember.profileImageUrl() != null) {
            claims.put(FirebaseIdTokenVerifier.CLAIM_CUSTOM_PROFILE_IMAGE_URL, kakaoMember.profileImageUrl());
        }
        return claims;
    }

    @Override
    public void deleteUser(String firebaseUid) {
        try {
            requireAuth().deleteUser(firebaseUid);
        } catch (FirebaseAuthException exception) {
            if (exception.getAuthErrorCode() != AuthErrorCode.USER_NOT_FOUND) {
                throw new IllegalStateException("user delete failed", exception);
            }
        }
    }

    /** 만든 앱의 설정 (서비스 계정 없으면 빈 값) */
    Optional<FirebaseOptions> findOptions() {
        return firebaseApp.map(FirebaseApp::getOptions);
    }

    @Override
    public void destroy() {
        firebaseApp.ifPresent(FirebaseApp::delete);
    }

    private FirebaseAuth requireAuth() {
        return FirebaseAuth.getInstance(firebaseApp.orElseThrow(() -> new IllegalStateException("service account missing")));
    }

    // 서비스 계정 JSON(base64) > 이 빈 전용 FirebaseApp (이름이 겹치지 않게)
    private static Optional<FirebaseApp> initialize(FirebaseAuthProperties properties) {
        if (!properties.hasServiceAccount()) {
            log.info("[firebase admin] service account missing : kakao sign-in and user delete are off");
            return Optional.empty();
        }
        try {
            byte[] serviceAccountJson = Base64.getMimeDecoder().decode(properties.serviceAccountJson().strip());
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(new ByteArrayInputStream(serviceAccountJson)))
                    .setProjectId(properties.projectId())
                    .setConnectTimeout(CALL_TIMEOUT_MILLISECONDS)
                    .setReadTimeout(CALL_TIMEOUT_MILLISECONDS)
                    .build();
            return Optional.of(FirebaseApp.initializeApp(options, "secbrief-auth-" + UUID.randomUUID()));
        } catch (IOException | IllegalArgumentException exception) {
            log.error("[firebase admin] service account unreadable : cause={}", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
