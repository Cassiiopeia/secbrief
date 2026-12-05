/**
 * 로그인 설정 단일 원본 (#127): 공개 값만 (비밀값 없음)
 * Google 웹 클라이언트 id: Firebase 프로젝트 secbrief-515308 의 OAuth 웹 클라이언트 (google-services.json client_type 3 과 같음)
 * iOS plist 에 WEB_CLIENT_ID 가 없어 자동 찾기를 쓰지 않음
 * 카카오 네이티브 앱 키: mobile/.env 의 EXPO_PUBLIC_KAKAO_NATIVE_APP_KEY (app.config.js 도 같은 값, 비면 카카오 버튼 숨김)
 */
export const accountConfig = {
  googleWebClientId: '105680224180-7hb670oipdrdifu601mnipqbfh8slne4.apps.googleusercontent.com',
  kakaoNativeAppKey: process.env.EXPO_PUBLIC_KAKAO_NATIVE_APP_KEY || undefined,
} as const;
