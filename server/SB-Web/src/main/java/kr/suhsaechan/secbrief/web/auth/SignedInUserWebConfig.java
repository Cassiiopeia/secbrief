package kr.suhsaechan.secbrief.web.auth;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 로그인 사용자 인자 해석기 등록 (#127)
 */
@Configuration
@RequiredArgsConstructor
public class SignedInUserWebConfig implements WebMvcConfigurer {

    private final ObjectProvider<FirebaseIdTokenVerifier> firebaseIdTokenVerifierProvider;

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new SignedInUserArgumentResolver(firebaseIdTokenVerifierProvider));
    }
}
