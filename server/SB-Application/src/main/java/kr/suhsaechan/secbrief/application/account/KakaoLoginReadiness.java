package kr.suhsaechan.secbrief.application.account;

/**
 * 카카오 로그인에 필요한 운영 설정(네이티브 앱 키, Firebase 서비스 계정)이 있는지
 */
public interface KakaoLoginReadiness {

    boolean isKakaoLoginConfigured();
}
