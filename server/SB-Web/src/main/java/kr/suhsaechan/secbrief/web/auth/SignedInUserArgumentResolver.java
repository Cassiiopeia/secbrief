package kr.suhsaechan.secbrief.web.auth;

import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * @SignedInFirebaseUser SignedInUser 인자 채우기: Authorization 헤더 > Bearer 토큰 > FirebaseIdTokenVerifier
 * 검증기는 처음 쓸 때 찾음 (컨트롤러 슬라이스 테스트는 검증기 빈 없이 뜸)
 */
@RequiredArgsConstructor
public class SignedInUserArgumentResolver implements HandlerMethodArgumentResolver {

    private static final String BEARER_PREFIX = "Bearer ";

    private final ObjectProvider<FirebaseIdTokenVerifier> firebaseIdTokenVerifierProvider;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(SignedInFirebaseUser.class)
                && SignedInUser.class.equals(parameter.getParameterType());
    }

    @Override
    public SignedInUser resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                        NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        SignedInFirebaseUser annotation = parameter.getParameterAnnotation(SignedInFirebaseUser.class);
        String authorization = webRequest.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || authorization.isBlank()) {
            if (annotation != null && annotation.isRequired()) {
                throw new CustomException(ErrorCode.AUTH_TOKEN_MISSING);
            }
            return null;
        }
        if (annotation != null && annotation.isInvalidTokenIgnored()) {
            return findVerifiedUser(authorization);
        }
        return verify(authorization);
    }

    // 인증 실패 > null (비로그인 응답)
    private SignedInUser findVerifiedUser(String authorization) {
        try {
            return verify(authorization);
        } catch (CustomException exception) {
            return null;
        }
    }

    private SignedInUser verify(String authorization) {
        if (!authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            throw new CustomException(ErrorCode.AUTH_TOKEN_INVALID, "not bearer");
        }
        return firebaseIdTokenVerifierProvider.getObject().verify(authorization.substring(BEARER_PREFIX.length()).strip());
    }
}
