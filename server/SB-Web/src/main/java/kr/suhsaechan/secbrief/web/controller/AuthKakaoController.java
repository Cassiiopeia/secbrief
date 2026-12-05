package kr.suhsaechan.secbrief.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.account.KakaoNonceResponse;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.web.auth.KakaoFirebaseTokenRequest;
import kr.suhsaechan.secbrief.web.auth.KakaoFirebaseTokenResponse;
import kr.suhsaechan.secbrief.web.auth.KakaoSignInTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 카카오 로그인 API (인증 없음): 1회용 nonce 발급 > (앱 카카오 로그인) > ID 토큰 > Firebase 커스텀 토큰
 */
@RestController
@RequiredArgsConstructor
public class AuthKakaoController {

    private final KakaoSignInTokenService kakaoSignInTokenService;

    @PostMapping("/api/v1/auth/kakao/nonce")
    public ApiResponse<KakaoNonceResponse> issueNonce(HttpServletRequest servletRequest) {
        return ApiResponse.of(kakaoSignInTokenService.issueNonce(servletRequest.getRemoteAddr()));
    }

    @PostMapping("/api/v1/auth/kakao/firebase-token")
    public ApiResponse<KakaoFirebaseTokenResponse> exchangeToken(@Valid @RequestBody KakaoFirebaseTokenRequest request,
                                                                 HttpServletRequest servletRequest) {
        return ApiResponse.of(kakaoSignInTokenService.exchange(request, servletRequest.getRemoteAddr()));
    }
}
