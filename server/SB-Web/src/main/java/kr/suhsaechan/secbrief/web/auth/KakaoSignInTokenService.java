package kr.suhsaechan.secbrief.web.auth;

import kr.suhsaechan.secbrief.application.account.AuthProviderService;
import kr.suhsaechan.secbrief.application.account.KakaoNonceResponse;
import kr.suhsaechan.secbrief.application.account.KakaoSignInNonceService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 카카오 로그인: nonce 발급, 토큰 교환
 * 교환 순서: 속도 제한 > 사용 가능 확인 > ID 토큰 검증 > 1회용 nonce·토큰 소비 > Firebase 커스텀 토큰
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KakaoSignInTokenService {

    private final KakaoTokenExchangeRateLimiter kakaoTokenExchangeRateLimiter;
    private final AuthProviderService authProviderService;
    private final KakaoIdTokenVerifier kakaoIdTokenVerifier;
    private final FirebaseAdminGateway firebaseAdminGateway;
    private final KakaoSignInNonceService kakaoSignInNonceService;
    private final ApiUsageCounter apiUsageCounter;

    public KakaoNonceResponse issueNonce(String clientAddress) {
        requireAvailable(clientAddress);
        return kakaoSignInNonceService.issue();
    }

    public KakaoFirebaseTokenResponse exchange(KakaoFirebaseTokenRequest request, String clientAddress) {
        requireAvailable(clientAddress);
        String kakaoMemberId = kakaoIdTokenVerifier.verifyAndExtractMemberId(request.idToken(), request.rawNonce());
        // 같은 nonce·토큰 두 번째 사용 거부
        kakaoSignInNonceService.consume(request.rawNonce(), request.idToken()).ifPresent(this::reject);
        String customToken = firebaseAdminGateway.createKakaoCustomToken(kakaoMemberId);
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_KAKAO_TOKEN_ISSUED);
        return new KakaoFirebaseTokenResponse(customToken);
    }

    private void requireAvailable(String clientAddress) {
        kakaoTokenExchangeRateLimiter.requireAllowed(clientAddress);
        if (!authProviderService.isKakaoAvailable()) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_DISABLED);
        }
    }

    private void reject(String reason) {
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_KAKAO_TOKEN_REJECTED);
        log.info("[auth kakao] rejected 401 : reason={}", reason);
        throw new CustomException(ErrorCode.AUTH_PROVIDER_TOKEN_INVALID, reason);
    }
}
