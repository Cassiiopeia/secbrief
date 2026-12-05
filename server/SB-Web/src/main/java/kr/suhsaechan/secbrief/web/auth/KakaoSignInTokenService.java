package kr.suhsaechan.secbrief.web.auth;

import kr.suhsaechan.secbrief.application.account.AuthProviderService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 카카오 로그인 교환: 속도 제한 > 카카오 로그인 사용 가능 확인 > ID 토큰 검증 > Firebase 커스텀 토큰
 */
@Service
@RequiredArgsConstructor
public class KakaoSignInTokenService {

    private final KakaoTokenExchangeRateLimiter kakaoTokenExchangeRateLimiter;
    private final AuthProviderService authProviderService;
    private final KakaoIdTokenVerifier kakaoIdTokenVerifier;
    private final FirebaseAdminGateway firebaseAdminGateway;
    private final ApiUsageCounter apiUsageCounter;

    public KakaoFirebaseTokenResponse exchange(KakaoFirebaseTokenRequest request, String clientAddress) {
        kakaoTokenExchangeRateLimiter.requireAllowed(clientAddress);
        if (!authProviderService.isKakaoAvailable()) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_DISABLED);
        }
        String kakaoMemberId = kakaoIdTokenVerifier.verifyAndExtractMemberId(request.idToken(), request.rawNonce());
        String customToken = firebaseAdminGateway.createKakaoCustomToken(kakaoMemberId);
        apiUsageCounter.increment(ApiUsageGroup.ACCOUNT_KAKAO_TOKEN_ISSUED);
        return new KakaoFirebaseTokenResponse(customToken);
    }
}
