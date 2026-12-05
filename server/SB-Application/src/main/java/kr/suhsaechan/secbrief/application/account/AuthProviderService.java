package kr.suhsaechan.secbrief.application.account;

import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 로그인 시트에 보일 공급자 (표시 순서 카카오 > Apple > Google): 웹은 로그인 없음
 * 카카오: 설정 AUTH_KAKAO_ENABLED + 운영 설정(네이티브 앱 키, 서비스 계정). Apple: iOS 늘, Android 는 AUTH_APPLE_ON_ANDROID_ENABLED
 */
@Service
@RequiredArgsConstructor
public class AuthProviderService {

    private final SystemConfigService systemConfigService;
    private final KakaoLoginReadiness kakaoLoginReadiness;

    public AuthProviderListResponse findProviders(ClientPlatform platform) {
        boolean isAccountFeatureEnabled = systemConfigService.getBoolean(ConfigKey.ACCOUNT_FEATURES_ENABLED);
        if (platform == ClientPlatform.WEB) {
            return new AuthProviderListResponse(List.of(), isAccountFeatureEnabled);
        }
        List<AccountProvider> providers = new ArrayList<>();
        if (isKakaoAvailable()) {
            providers.add(AccountProvider.KAKAO);
        }
        if (platform == ClientPlatform.IOS || systemConfigService.getBoolean(ConfigKey.AUTH_APPLE_ON_ANDROID_ENABLED)) {
            providers.add(AccountProvider.APPLE);
        }
        providers.add(AccountProvider.GOOGLE);
        return new AuthProviderListResponse(providers, isAccountFeatureEnabled);
    }

    public boolean isKakaoAvailable() {
        return systemConfigService.getBoolean(ConfigKey.AUTH_KAKAO_ENABLED) && kakaoLoginReadiness.isKakaoLoginConfigured();
    }
}
