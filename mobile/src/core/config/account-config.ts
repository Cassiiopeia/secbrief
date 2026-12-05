/**
 * 로그인 설정 단일 원본 (#127): 공개 값만 (비밀값 없음)
 * Google 웹 클라이언트 id: Firebase 프로젝트 secbrief-515308 의 OAuth 웹 클라이언트 (google-services.json client_type 3 과 같음)
 * iOS plist 에 WEB_CLIENT_ID 가 없어 자동 찾기를 쓰지 않음
 */
export const accountConfig = {
  googleWebClientId: '105680224180-7hb670oipdrdifu601mnipqbfh8slne4.apps.googleusercontent.com',
  // 저장 N건째에 로그인 안내 (평생 1번)
  loginPromptSavedArticleCount: 5,
} as const;
