package kr.suhsaechan.secbrief.application.account;

import java.util.List;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 로그인 시트에 보일 공급자 (표시 순서, 설계 §3.6): iOS 늘 Apple·Google (App Store 4.8)
 * Android 는 설정 AUTH_APPLE_ON_ANDROID_ENABLED 가 켜져야 Apple 포함, 웹은 로그인 없음
 */
@Service
@RequiredArgsConstructor
public class AuthProviderService {

    private final SystemConfigService systemConfigService;

    public AuthProviderListResponse findProviders(ClientPlatform platform) {
        return new AuthProviderListResponse(switch (platform) {
            case IOS -> List.of(AccountProvider.APPLE, AccountProvider.GOOGLE);
            case ANDROID -> systemConfigService.getBoolean(ConfigKey.AUTH_APPLE_ON_ANDROID_ENABLED)
                    ? List.of(AccountProvider.APPLE, AccountProvider.GOOGLE)
                    : List.of(AccountProvider.GOOGLE);
            case WEB -> List.of();
        });
    }
}
