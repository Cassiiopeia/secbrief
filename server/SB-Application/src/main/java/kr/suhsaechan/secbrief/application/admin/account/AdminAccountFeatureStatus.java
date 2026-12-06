package kr.suhsaechan.secbrief.application.admin.account;

/**
 * 계정 기능 상태 한 줄: 스위치 4개(계정 기능 보이기, 카카오 로그인 보이기, 관심 사안 후속 알림, 미사용 계정 알림)
 * + 운영 설정 여부 2개(카카오 로그인 키·서비스 계정, 카카오 연결 끊기 키). 값 자체는 담지 않음
 */
public record AdminAccountFeatureStatus(boolean isAccountFeaturesEnabled, boolean isKakaoLoginEnabled,
                                        boolean isKakaoLoginConfigured, boolean isKakaoUnlinkConfigured,
                                        boolean isFollowedStoryAlertEnabled, boolean isInactiveAccountPushEnabled) {
}
