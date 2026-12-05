package kr.suhsaechan.secbrief.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.web.auth.KakaoFirebaseTokenRequest;
import kr.suhsaechan.secbrief.web.auth.KakaoFirebaseTokenResponse;
import kr.suhsaechan.secbrief.web.auth.KakaoSignInTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 카카오 로그인 API (인증 없음): 카카오 ID 토큰 > Firebase 커스텀 토큰
 */
@RestController
@RequiredArgsConstructor
public class AuthKakaoController {

    // 리버스 프록시가 넣는 원래 접속 주소 (쉼표 목록의 첫 값)
    private static final String FORWARDED_FOR_HEADER = "X-Forwarded-For";

    private final KakaoSignInTokenService kakaoSignInTokenService;

    @PostMapping("/api/v1/auth/kakao/firebase-token")
    public ApiResponse<KakaoFirebaseTokenResponse> exchangeToken(@Valid @RequestBody KakaoFirebaseTokenRequest request,
                                                                 HttpServletRequest servletRequest) {
        return ApiResponse.of(kakaoSignInTokenService.exchange(request, toClientAddress(servletRequest)));
    }

    private static String toClientAddress(HttpServletRequest servletRequest) {
        String forwardedFor = servletRequest.getHeader(FORWARDED_FOR_HEADER);
        return forwardedFor == null || forwardedFor.isBlank()
                ? servletRequest.getRemoteAddr() : forwardedFor.split(",", 2)[0].strip();
    }
}
