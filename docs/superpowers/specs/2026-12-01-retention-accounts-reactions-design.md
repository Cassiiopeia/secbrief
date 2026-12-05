# 리텐션: 재방문 측정 · 저장 · 좋아요 · Firebase 로그인 설계 (#127)

상태: **확정 (2026-12-01)**. 이 문서의 계약(§6)과 작업 목록(§11)대로 서버·앱을 나눠 병렬 구현한다.
기준: `develop` baae783 (v0.14.5 이후), 2026-12-01.

## 0. 확정한 결정

사용자 결정(2026-12-01)과 나머지 ★추천안을 모두 확정했다. 바꾸려면 이 표부터 고친다.

| # | 질문 | 확정 | 근거 |
|---|---|---|---|
| 1 | 이번 범위 | **로그인까지 한 번에**: 재방문 측정 + 저장 + 좋아요 + Apple·Google 로그인 + 계정 삭제 + 기기 데이터 합치기 | 사용자 |
| 2 | 재방문 측정 | 식별값 없는 코호트 건수 (`app_open_daily`) | ★ |
| 3 | 좋아요 수 | **기사 상세에 숫자 표시** (목록 카드에는 안 보임, #137 배지 정책) | 사용자 |
| 4 | 관심 있어요 | 새 버튼 없음. 기존 `SbSubscribePill`(#128) "알림 받기" 그대로 | ★ |
| 5 | 상세 아래 줄 | 원문 보기 + 좋아요(숫자) + 저장 + 공유. 링크 복사는 확인된 정보 카드 끝 "원문 링크 복사" 행으로 | 시안 (a) A안 |
| 6 | 저장한 소식 들어가는 곳 | 더보기 "내 소식" 묶음 맨 위 행 > 새 화면 `saved-articles` | ★ + 시안 (b) A안 |
| 7 | 로그인 공급자 | **Apple + Google, Android·iOS 모두**, **기존 Firebase 프로젝트 하나의 Firebase Authentication** (새 프로젝트 안 만듦). 카카오는 다음 단계 | 사용자 |
| 8 | 로그인 때 합치기 | 관심 기술·저장·읽음 합집합, 받는 방식은 기존 계정 값, 알림 종류·방해 금지·논문 묶음은 기기 | ★ (사용자 확인) |
| 9 | 로그아웃 | 기기에 사본 남김, 알림 유지, 계정 연결만 끊음 | ★ (사용자 확인) |
| 10 | 장기 미사용 계정 | 2년 미접속이면 삭제. 삭제 30일 전부터 앱을 열면 안내 1번 | ★ |
| 11 | 읽음 동기화 | 최근 500건 | ★ |
| 12 | 저장한 글 알림 | 이번 범위 밖 (다음 단계, 기본 꺼짐으로) | ★ |
| 13 | 화면 | 시안 3묶음 x 3안 비교 후 A안 확정 (§8) | 사용자 위임 > 추천 |

## 1. 지금 상태 (코드에서 확인)

| 영역 | 지금 | 위치 |
|---|---|---|
| 사용자 식별 | 계정 없음. 서버가 아는 기기는 알림을 켠 기기의 푸시 토큰뿐 (`push_device`) | V0.5.0, #119 |
| 관심 기술·받는 방식 | 기기(`secbrief.alertInterests`, `secbrief.alertDigest`) + 기기 등록 때 `push_device` 에 복사 | #93, #128 |
| 읽음 기록 | 기기에만 (`secbrief.readArticleIds` 최근 500건) | `read-article-storage.ts` |
| 설치 id | 기기 임의 UUID(`secbrief.installationId`), 서버는 의견 보내기에서만 SHA-256 해시 저장 | #149 `FeedbackSubmissionPolicy` |
| 이용 집계 | `api_usage_daily(usage_date, usage_group, request_count)` 건수만 | `ApiUsageCountFilter`, `ApiUsageGroup` |
| 서버 인증 | Spring Security 는 관리자 폼 로그인 전용, `/api/**` 는 모두 `permitAll` | `SecurityConfig` |
| Firebase | 프로젝트 `secbrief-515308`. Android `google-services.json`(FCM, 비밀값 `GOOGLE_SERVICES_JSON`). iOS 앱 등록·`GOOGLE_SERVICE_INFO_PLIST` 비밀값 있음(2026-12-01), iOS 워크플로가 파일로 쓰지만 **`app.config.js` 가 `ios.googleServicesFile` 을 넣지 않아 아직 쓰이지 않음** | `mobile/app.config.js`, iOS TestFlight 워크플로 220~226행 |
| Firebase 서비스 계정 | **서버에 없음.** FCM 발송 서비스 계정(`secbrief-push-sender`)은 Expo 프로젝트에만 등록돼 있음 | `mobile/CLAUDE.md` |
| 개인정보처리방침 | `site/privacy.html` (시행일 2026-11-26): "회원가입과 로그인을 요구하지 않습니다", "기기 식별값은 푸시 토큰 말고는 수집하지 않습니다". **#149 의견 보내기(설치 id 해시·회신 이메일·기기 정보·첨부 사진)도 빠져 있음** | §10 |

## 2. 목표와 지표

목표: 다시 열 이유를 만든다 (나중에 읽을 글, 내 기술 소식, 기기를 바꿔도 이어짐). 효과를 재려면 재방문 측정이 함께 들어가야 한다.

| 지표 | 정의 | 출처 |
|---|---|---|
| D1 / D7 / D30 | 첫 실행 날(서울) 코호트 중 N일 뒤 앱을 연 기기 비율 | `app_open_daily` |
| 일 활성 기기 | 그날 앱을 연 기기 수 | `app_open_daily` 합 |
| 저장 · 저장 풀기 | 일별 건수 | `api_usage_daily` (`ARTICLE_SAVE`, `ARTICLE_UNSAVE`) |
| 좋아요 | 일별 수, 기사별 수 | `article_like` |
| 로그인 안내 > 로그인 | 안내 노출·닫기 > 가입·로그인 | `api_usage_daily` (`LOGIN_PROMPT_*`, `ACCOUNT_*`) |
| 구독 알약 | #128 알약 보임·누름 | `api_usage_daily` (`SUBSCRIBE_PILL_*`) |
| 알림 누름률·만족 | 기존 값 | #129, #165 |

### 2.1 식별값 없는 코호트 집계

- 기기는 처음 실행한 서울 날짜를 `secbrief.firstOpenedOn` 에 둔다 (업데이트 뒤 첫 실행 = 코호트 시작).
- 서울 날짜가 바뀐 뒤 첫 앞으로 오기에서 1번 `POST /api/v1/app-opens` (보낸 날은 `secbrief.lastAppOpenReportedOn`).
- 서버는 `(open_date, first_opened_on, platform)` 행을 +1 만 한다. 설치 id·토큰·IP 를 받지도 저장하지도 않는다.
- 한계: 재설치·저장소 초기화는 새 코호트. 표본이 작아 주 단위로 본다.

## 3. 로그인 구조 (Firebase Authentication)

### 3.1 한 줄 흐름

```
앱: 공급자 로그인(Apple·Google) > 자격을 Firebase Auth 에 넘김 > Firebase ID 토큰
앱 > 서버: Authorization: Bearer <Firebase ID 토큰> (로그인·/api/v1/me/** 만)
서버: Firebase 공개키(JWKS)로 서명·iss·aud·exp·auth_time·sub 검증 > uid 로 계정 찾기/만들기
```

- **자체 세션·refresh 토큰을 만들지 않는다.** Firebase SDK 가 기기에서 세션을 유지하고 ID 토큰(1시간)을 알아서 새로 받는다. 앱은 요청마다 `getIdToken()` 값을 붙인다. 그래서 `expo-secure-store`·세션 표가 필요 없다.
- 공개 API(`/api/**`)는 지금처럼 인증 없이 열려 있다. 토큰은 `/api/v1/auth/**`, `/api/v1/me/**` 와 "있으면 계정으로" 처리하는 좋아요·기기 등록에서만 읽는다.

### 3.2 공급자별 앱 처리

| 공급자 · 플랫폼 | 앱에서 | Firebase 로 넘기기 |
|---|---|---|
| Google · Android·iOS | `react-native-nitro-google-signin` 으로 Google ID 토큰 (Android Credential Manager) | `GoogleAuthProvider.credential(idToken)` > `signInWithCredential` |
| Apple · iOS | `expo-apple-authentication` `signInAsync({ requestedScopes: [], nonce: sha256(rawNonce) })` > `identityToken`, `authorizationCode` | `new OAuthProvider('apple.com').credential({ idToken, rawNonce })` > `signInWithCredential` |
| Apple · Android | 네이티브 Apple 로그인 없음 > **Firebase 웹 흐름** `signInWithPopup(auth, new OAuthProvider('apple.com'))` (RNFirebase 가 Android `startActivityForSignInWithProvider` 로 바꿔 Custom Tab 을 띄움) | 같은 호출 안에서 끝남. **§3.6 플래그가 켜질 때까지 버튼 숨김** |

- 이름·이메일은 요청하지 않는다 (Apple `requestedScopes: []`). 다만 **Google 로그인은 Firebase 사용자 기록에 이메일·이름·사진이 남는다** (Firebase 가 Google 계정 정보로 사용자를 만듦). 우리 서버는 uid 와 공급자 이름만 저장하고 토큰의 이메일 값은 버린다. 이 점은 방침에 적는다 (§10).
- Firebase 설정 "이메일 주소당 계정 1개"는 기본값 그대로 둔다. Apple 이메일 숨기기를 쓰면 같은 사람이 Apple·Google 로 계정 2개를 가질 수 있다. 공급자 연결(한 계정에 둘 다)은 이번 범위 밖.

### 3.3 서버 토큰 검증 (Firebase ID 토큰만)

| 항목 | 값 |
|---|---|
| 공개키 | `https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com` (JWK, `Cache-Control: max-age` 만큼 캐시. X.509 형식은 `.../robot/v1/metadata/x509/securetoken@system.gserviceaccount.com`) |
| 헤더 | `alg = RS256`, `kid` 가 공개키 중 하나 |
| `aud` | Firebase 프로젝트 ID |
| `iss` | `https://securetoken.google.com/<프로젝트 ID>` |
| `exp` 미래, `iat`·`auth_time` 과거, `sub` 비지 않음 (= uid) | |
| 공급자 | `firebase.sign_in_provider` (`google.com` > `GOOGLE`, `apple.com` > `APPLE`, 그 밖은 거부) |

- 구현: `spring-security-oauth2-jose` 의 `NimbusJwtDecoder.withJwkSetUri(...)` + 위 검사 validator. **비밀값이 필요 없다** (프로젝트 ID 는 공개 설정값 `secbrief.auth.firebase.project-id`).
- Firebase Admin SDK·서비스 계정은 **쓰지 않는다.** 서버에 Firebase 서비스 계정이 없고(FCM 은 Expo 가 발송), 검증은 공개키로 충분하다. Firebase 사용자 삭제는 앱이 한다 (§5). 관리자가 대신 지워야 할 때는 Firebase 콘솔에서 uid 로 지운다.
- Apple identity token·Google ID token 을 서버가 직접 검증하지 않는다 (Firebase 가 검증해 ID 토큰을 줌). 참고 근거는 §12.

### 3.4 Firebase · Apple · Google 콘솔에 필요한 설정 (2026-12-01 진행 상태)

기존 Firebase 프로젝트 **`secbrief-515308`**(Android FCM 에 쓰는 것) 하나에서 한다. 새 프로젝트를 만들지 않는다.

| # | 어디 | 할 일 | 결과물 | 상태 |
|---|---|---|---|---|
| F1 | Firebase > Authentication | 시작하기, Sign-in method 에서 **Google 사용** (프로젝트 지원 이메일 지정) | - | **완료** |
| F2 | Firebase > 프로젝트 설정 > 내 앱 | **iOS 앱 추가**: 번들 ID `kr.suhsaechan.secbrief`, Team ID `CUK22HY6YC` | `GoogleService-Info.plist` > GitHub 비밀값 `GOOGLE_SERVICE_INFO_PLIST`(plist 원문) | **완료** |
| F3 | Firebase > Android 앱 `kr.suhsaechan.secbrief` | **SHA-1·SHA-256 등록**: 앱 서명 키 | `google-services.json` 다시 받기 > 비밀값 `GOOGLE_SERVICES_JSON`(원문) | **완료** (지금 앱 서명 키). 업로드 키·로컬 디버그 키는 테스트 APK 를 그 키로 서명할 때만 추가 |
| F4 | Google Cloud > OAuth 동의 화면 (같은 프로젝트) | 앱 이름 `시큐브리프`, 지원 이메일, 개인정보처리방침 URL, 앱 홈 URL | - | 확인 필요 |
| F5a | Firebase > Authentication > Apple | **Apple 사용** (iOS 기본 흐름: 번들 ID 로 받은 identity token 검증) | iOS Apple 로그인 | **완료** |
| A1 | Apple Developer > Identifiers > App ID `kr.suhsaechan.secbrief` | **Sign in with Apple** 기능 켜기 (Primary App ID) | 수동 서명 프로비저닝 프로파일 **다시 만들기** > iOS 서명 비밀값 갱신 | 확인 필요 (iOS 빌드 전 필수) |
| A2 | Apple Developer > Identifiers > Services IDs | Services ID **`kr.suhsaechan.secbrief.signin`**, Sign in with Apple 켜고 Primary App ID 연결, Domains `secbrief-515308.firebaseapp.com`, **Return URL `https://secbrief-515308.firebaseapp.com/__/auth/handler`** | Services ID | **완료** (2026-12-01) |
| A3 | Apple Developer > Keys | Sign in with Apple 키 만들기 (Primary App ID 연결) | Key ID `BZ5866H77J`, `.p8` (Firebase 콘솔에만 넣음, 레포·서버에 두지 않음) | **완료** (2026-12-01) |
| F5b | Firebase > Authentication > Apple | Services ID(A2), OAuth 코드 흐름 칸에 Team ID `CUK22HY6YC`·Key ID·`.p8` 내용(A3) | Android Apple 웹 흐름, **iOS 계정 삭제 때 `revokeToken`** 이 이 값을 씀 | **완료** (2026-12-01) |
| F6 | Firebase > Authentication > 설정 > 승인된 도메인 | `secbrief-515308.firebaseapp.com` 이 있는지 확인 (기본) | - | 확인 필요 |
| S1 | 서버 설정 | `secbrief.auth.firebase.project-id: secbrief-515308` (공개 값, `application.yml`) | - | 구현 때 (S7) |

- 공개 값 (레포에 둬도 됨): 프로젝트 ID `secbrief-515308`, iOS URL 스킴(REVERSED_CLIENT_ID) `com.googleusercontent.apps.105680224180-f48b01l7aamd1sciujkhen2oqtupns00`. URL 스킴은 Google 로그인 plugin 이 plist 에서 읽으므로 손으로 적지 않는다 (plist 가 없는 로컬 빌드만 plugin `iosUrlScheme` 옵션).
- A2·A3·F5b 는 2026-12-01 완료 (iOS 계정 삭제 때 Apple 연결 해제 동작). `AUTH_APPLE_ON_ANDROID_ENABLED`(설계 이름 `authAppleOnAndroidEnabled`)는 배포 후 Android 실기기 확인 뒤 관리자 설정에서 켠다 (기본 꺼짐).
- (기록) **A2·A3·F5b 가 끝나기 전**: Android 의 Apple 버튼은 서버 설정으로 숨긴다 (§3.6). iOS Apple 로그인은 되지만 **계정 삭제 때 Apple 토큰 철회가 실패한다** > iOS 에 로그인 기능을 배포하기 전에 A2·A3·F5b 를 끝내야 한다 (5.1.1(v)). 앱은 철회 실패를 삭제 실패로 보지 않고 계속 진행하되 `api_usage_daily` `ACCOUNT_APPLE_REVOKE_FAILED` 로 센다.
- `GOOGLE_SERVICE_INFO_PLIST`: iOS TestFlight 워크플로(`PROJECT-REACT-NATIVE-EXPO-IOS-TESTFLIGHT.yaml` 220~226행)가 이미 이 비밀값을 `mobile/GoogleService-Info.plist` 로 쓴다. 빠진 것은 **`app.config.js` 가 `ios.googleServicesFile` 을 넣는 부분**이다 (M1). 다른 iOS 빌드 워크플로가 생기면 같은 단계를 넣는다.
- Apple 비공개 이메일 릴레이 등록은 필요 없다 (Firebase 가 사용자에게 메일을 보내지 않음).
- 비밀값 단일 원본: Apple `.p8` 은 Firebase 콘솔 한 곳에만 둔다. 서버는 Apple·Google·Firebase 비밀값을 갖지 않는다 (서비스 계정 없음, §3.3 공개키 검증).

### 3.6 Android Apple 버튼 켜기 (서버 설정 플래그)

- 설정 저장소(`SystemConfigService`) 키 `authAppleOnAndroidEnabled` (1 켬, 0 끔, 기본 0). 관리자 `/admin/settings` 에서 바꾼다. 켜는 조건: A2·A3·F5b 완료 후 Android 테스트 빌드에서 Apple 로그인 확인.
- `GET /api/v1/auth/providers?platform=ANDROID|IOS` > `{"providers":["APPLE","GOOGLE"]}` (표시 순서). iOS 는 늘 `APPLE`·`GOOGLE` (4.8), Android 는 플래그가 0 이면 `GOOGLE` 만. 앱 바이너리를 바꾸지 않고 켤 수 있다 (Android Apple 은 Firebase 웹 흐름이라 앱 쪽 설정이 없음).
- 앱: 로그인 시트를 열 때 조회, 실패하면 iOS 는 Apple·Google, Android 는 Google 만 보인다. 결과는 앱 실행 동안만 기억한다.

### 3.5 앱 패키지와 네이티브 빌드

| 패키지 | 버전(2026-12-01 npm) | 용도 | Expo Go | 설정 |
|---|---|---|---|---|
| `@react-native-firebase/app`, `@react-native-firebase/auth` | 27.2.0 (Expo 58·RN 0.88 에서 시험됨) | Firebase Auth | **안 됨** (개발 빌드 필요) | plugins 에 둘 다, `expo-build-properties` `ios.useFrameworks: "dynamic"` (v27 은 SPM 전용, `static` 금지), `ios.googleServicesFile`·`android.googleServicesFile` |
| `expo-build-properties` | SDK 58 | 위 iOS 설정 | - | `npx expo install` |
| `expo-apple-authentication` | 58.0.3 | iOS Apple 로그인 | 됨 (빌드는 config plugin) | `ios.usesAppleSignIn: true`, plugins 에 추가. Android·웹 지원 안 함 |
| `react-native-nitro-google-signin` + `react-native-nitro-modules` | 2.3.1 (MIT, 2026-10-31) | Google ID 토큰 (Android Credential Manager, iOS Google Sign-In SDK) | **안 됨** | plugins 에 추가, `googleServicesFile` 로 웹 클라이언트 id·iOS URL scheme 자동 |
| `expo-crypto` | 58.0.9 | Apple nonce SHA-256 | 됨 | - |

- 고른 이유: `@react-native-google-signin/google-signin` 무료판은 **폐기 예정인 Android 레거시 Google Sign-In SDK** 위에 있고 Credential Manager 판은 유료다. RNFirebase·Expo 문서가 둘째 후보로 `react-native-nitro-google-signin`(무료, Credential Manager)을 함께 소개한다.
- **네이티브 빌드가 필요하다.** 모두 config plugin + prebuild 로 들어가며 앱 업데이트(스토어 심사)를 거친다. OTA 로는 못 넣는다.
- `useFrameworks: "dynamic"` 은 다른 네이티브 모듈(expo-notifications, reanimated, @expo/ui 등) 빌드에 영향을 줄 수 있다. 구현 첫 작업(M1)으로 iOS·Android 빌드가 되는지 먼저 확인한다. 안 되면 진행을 멈추고 보고한다.
- 웹 빌드(`react-native-web`)에서는 로그인 구역을 숨긴다 (RNFirebase 는 네이티브 전용, 파일 `.web.ts` 로 빈 구현).

## 4. 기기 데이터 > 계정 합치기 (로그인할 때 1번, 서버 한 트랜잭션)

| 데이터 | 빈 계정 (처음 로그인) | 쓰던 계정 (두 번째 기기) | 로그인 뒤 원본 |
|---|---|---|---|
| 관심 기술 (제품·분야·생태계 code) | 기기 값 | 합집합 (카탈로그에 없는 code 는 버림) | 계정 `account_interest` |
| 받는 방식 (즉시·아침 요약, 시각) | 기기 값 | 계정 값 유지 | 계정 `account` 열 |
| 저장한 소식 | 기기 값 | 합집합, 저장 시각은 이른 것, 300개 넘으면 오래된 것부터 버림 | 계정 `account_saved_article` |
| 읽은 소식 | 기기 값 | 합집합 후 최근 500 | 계정 `account_read_article` |
| 좋아요 (설치 id 해시 행) | 이 설치 행을 계정 행으로 옮김 | 같은 기사 중복은 1개 | 계정 행 |
| 알림 종류·방해 금지·논문 묶음 | 기기 | 기기 | 기기 (`push_device`) |
| 알림함 읽음 기록 | 기기 | 기기 | 기기 |

- 서버가 합친 결과(`mergedState`)를 돌려주고 앱은 그 값으로 기기 저장소를 덮어쓴다 (기기 사본 = 계정 값의 캐시).
- `push_device.account_id` 로 로그인한 기기를 계정에 잇는다. 알림 판정(`AlertRoutingPolicy`)은 계정이 연결된 기기면 계정 관심 기술·받는 방식을, 아니면 기기 값을 읽는다 (사본을 두 곳에 두지 않음).
- 로그인 중 관심 기술·받는 방식 변경은 `/api/v1/me/**` 로 보낸다. 로그인한 기기가 `PUT /api/v1/push-devices` 를 부르면 서버는 요청의 관심 기술·받는 방식을 무시하고 계정 값을 돌려준다.
- 로그아웃: Firebase `signOut` + `POST /api/v1/auth/sign-out`(기기 연결 끊기). 서버는 끊을 때 계정 관심 기술·받는 방식을 `push_device` 에 복사해 알림이 끊기지 않게 한다. 기기 사본은 그대로 둔다.
- 다른 계정으로 로그인하면 그 계정과 지금 기기 사본을 같은 규칙으로 합친다.

## 5. 계정 삭제 흐름

```
더보기 > 계정 관리 > 계정 삭제
  > 확인 대화상자 (SbDialog: 지워지는 것 목록, 취소 · 삭제하기)
  > 같은 공급자로 다시 로그인 (Firebase 가 최근 로그인을 요구, iOS Apple 은 authorizationCode 를 새로 받음)
  > iOS Apple 이면 revokeToken(auth, authorizationCode)   (Firebase 가 Apple /auth/revoke 호출)
                                                          (실패해도 계속, ACCOUNT_APPLE_REVOKE_FAILED 로 셈: §3.4 F5b 전에는 실패함)
  > DELETE /api/v1/me   (계정·관심 기술·저장·읽음·좋아요(계정 행) 삭제, push_device.account_id 비움, 감사 기록)
  > Firebase currentUser.delete()
  > 결과 화면 "계정을 삭제했어요" (기기 사본은 남음, 로그아웃 상태)
```

- 순서 이유: 우리 서버 데이터 삭제를 먼저 끝낸다. Firebase 사용자 삭제가 실패하면 에러 코드와 "다시 시도" 를 보이고, 다시 누르면 Firebase 삭제만 한다 (서버 `DELETE /api/v1/me` 는 계정이 없어도 204).
- 다시 로그인 취소·실패: 아무것도 지우지 않고 대화상자를 닫는다 (토스트 + 에러 코드).
- **Android 에서 Apple 계정을 지울 때는 Apple 토큰 철회를 앱에서 할 수 없다** (RNFirebase 27 `revokeToken` 은 Android 에서 동작하지 않음: 네이티브 코드 "Revocation is not implemented on Android"). 결과 화면에 "Apple ID 설정 > Apple로 로그인에서 시큐브리프 연결을 끊을 수 있어요" 한 줄을 더한다. iOS 앱(심사 대상)에서는 철회한다.
- 관리자 삭제(이메일 요청): `/admin/accounts` 에서 계정 번호로 삭제 > 서버 데이터 삭제 + 감사 기록 + 화면에 Firebase uid 를 보여 주고 "Firebase 콘솔에서 이 uid 를 지워 주세요" 안내 (Admin SDK 없음).
- `site/delete-data.html` 을 계정 기준으로 고친다 (앱 안 삭제 경로 + 이메일 요청).
- 장기 미사용: 매일 1번, `last_seen_at` 2년 지난 계정 삭제. 23개월 지난 계정이 앱을 열면 계정은 유지하고, `GET /api/v1/me/state` 응답 `cancelledDeletionOn`(이번 방문으로 취소된 정리 예정일)으로 안내 1번. 정리 30일 전부터 연결 기기에는 푸시 1번 (#299).

## 6. 서버 <-> 앱 API 계약 (확정)

공통: 응답은 기존 `ApiResponse.of` 감싸기, 오류는 `CustomException(ErrorCode)` (본문 `errorCode`). 날짜는 `YYYY-MM-DD`(서울), 시각은 ISO-8601 UTC. `platform` 은 `ANDROID`·`IOS`·`WEB`.
인증이 필요한 곳은 헤더 `Authorization: Bearer <Firebase ID 토큰>`. "선택" 은 있으면 계정으로, 없으면 설치 id 로 처리한다.
배포 전환 중 이전 서버가 404 를 주면 앱은 조용히 넘긴다 (화면은 그대로, 로그인 구역은 "잠시 뒤 다시 시도해 주세요" + 에러 코드).

### 6.1 재방문 · 사용 이벤트 (인증 없음)

| API | 요청 | 응답 |
|---|---|---|
| `POST /api/v1/app-opens` | `{"firstOpenedOn":"2026-11-20","platform":"IOS"}` | 204. 미래 날짜·2020-01-01 이전·모르는 플랫폼은 세지 않고 204 |
| `POST /api/v1/usage-events` | `{"type":"ARTICLE_SAVE"}` | 204. type: `ARTICLE_SAVE`, `ARTICLE_UNSAVE`, `SUBSCRIBE_PILL_SHOWN`, `SUBSCRIBE_PILL_TAPPED`, `LOGIN_PROMPT_SHOWN`, `LOGIN_PROMPT_DISMISSED`. 모르는 type 은 세지 않고 204 |

### 6.2 기사 묶음 · 좋아요

`GET /api/v1/articles/by-ids?ids=12,15,9` (최대 50, 없는·숨긴 id 는 빠짐, 순서는 요청 순서) > 기존 목록(`ArticlePageResponse`)의 항목과 같은 카드 모양 배열:
```json
{"articles":[{"id":12,"title":"...","kindLabel":"취약점","sourceName":"KISA 보호나라","publishedAt":"2026-12-01T00:12:00Z","...":"(목록 항목과 같은 칸)"}]}
```

기사 상세 `GET /api/v1/articles/{id}` 응답에 `"likeCount": 12` (정수, 0 이상) 를 더한다.

| API | 요청 (인증 선택) | 응답 |
|---|---|---|
| `PUT /api/v1/articles/{id}/like` | `{"installationId":"<uuid>"}` | `{"articleId":12,"isLiked":true,"likeCount":13}` (이미 눌렀어도 같은 응답) |
| `DELETE /api/v1/articles/{id}/like` | `{"installationId":"<uuid>"}` | `{"articleId":12,"isLiked":false,"likeCount":12}` |
| `POST /api/v1/articles/likes/state` | `{"installationId":"<uuid>","articleIds":[12,15]}` (≤50) | `{"likedArticleIds":[12]}` |

- 주인: 토큰이 있으면 계정, 없으면 `SHA-256(installationId)` (#149 와 같은 해시, `FeedbackSubmissionPolicy` 의 해시를 공통으로 뺌).
- 속도 제한: 주인당 1분 20번, 서버 전체 1분 600번 > 429 `REACTION_RATE_LIMITED`. 없는 기사 404 `ARTICLE_NOT_FOUND`(기존).

### 6.3 로그인 · 계정 (인증 필수)

`POST /api/v1/auth/sign-in`
```json
{
  "installationId": "<uuid>",
  "platform": "IOS",
  "pushToken": "ExponentPushToken[...] 또는 null",
  "deviceState": {
    "interests": {"productCodes":["fortios"],"fieldCodes":["network"],"ecosystemCodes":[]},
    "digest": {"deliveryMode":"DIGEST","digestTime":"08:00"},
    "savedArticles": [{"articleId":12,"savedAt":"2026-12-01T01:00:00Z"}],
    "readArticleIds": [12, 9]
  }
}
```
응답:
```json
{
  "account": {"id": 31, "provider": "GOOGLE", "isNewAccount": true},
  "mergedState": {
    "interests": {"productCodes":["fortios"],"fieldCodes":["network"],"ecosystemCodes":[]},
    "digest": {"deliveryMode":"DIGEST","digestTime":"08:00"},
    "savedArticles": [{"articleId":12,"savedAt":"2026-12-01T01:00:00Z"}],
    "readArticleIds": [12, 9]
  }
}
```
- `interests` 는 기존 `InterestsRequest`(제품·분야·생태계 code 목록, 소문자 code), `digest` 는 `DigestSettingsRequest`(`deliveryMode` IMMEDIATE·DIGEST, `digestTime` HH:mm) 와 같은 이름·값. 카탈로그에 없는 code 는 빠진 채 돌아온다. `pushToken` 이 있고 그 기기 행이 있으면 `push_device.account_id` 연결.

| API | 요청 | 응답 |
|---|---|---|
| `GET /api/v1/auth/providers?platform=ANDROID` (인증 없음) | - | `{"providers":["GOOGLE"]}` (§3.6, 표시 순서) |
| `POST /api/v1/auth/sign-out` | `{"pushToken":"... 또는 null"}` | 204 (기기 연결 끊고 계정 값을 기기 행에 복사) |
| `GET /api/v1/me/state` | - | `mergedState` 와 같은 모양 + `"cancelledDeletionOn": null 또는 "2027-01-01"`. 부를 때 `last_seen_at` 갱신 |
| `PUT /api/v1/me/saved-articles/{articleId}` | - | `{"articleId":12,"savedAt":"..."}` (이미 있으면 같은 응답). 300개면 409 `SAVED_ARTICLE_LIMIT_EXCEEDED` |
| `DELETE /api/v1/me/saved-articles/{articleId}` | - | 204 |
| `GET /api/v1/me/saved-articles` | - | `{"articles":[{ "savedAt":"...", "article":{목록 카드 모양} }]}` 최신 저장순, 최대 300 (지워진 기사는 빠짐) |
| `POST /api/v1/me/read-articles` | `{"articleIds":[12,9]}` (≤50, 추가만) | 204 (최근 500 유지) |
| `PUT /api/v1/me/interests` | 기존 `InterestsRequest` 모양 | 기존 `InterestsResponse` 모양 |
| `PUT /api/v1/me/interests/toggle` | 기존 `InterestToggleRequest` 모양 | 기존 단건 응답 모양 |
| `PUT /api/v1/me/digest` | 기존 `DigestSettingsRequest` 모양 | 기존 `DigestSettingsResponse` 모양 |
| `DELETE /api/v1/me` | - | 204 (계정이 없어도 204) |

새 오류 코드:

| 코드 | HTTP | 사용자 문구 (해요체) |
|---|---|---|
| `AUTH_TOKEN_MISSING` | 401 | 로그인이 필요해요. 다시 로그인해 주세요. |
| `AUTH_TOKEN_INVALID` | 401 | 로그인 정보를 확인하지 못했어요. 다시 로그인해 주세요. |
| `AUTH_PROVIDER_NOT_SUPPORTED` | 400 | 지원하지 않는 로그인 방식이에요. |
| `ACCOUNT_NOT_FOUND` | 404 | 계정을 찾지 못했어요. 다시 로그인해 주세요. |
| `SAVED_ARTICLE_LIMIT_EXCEEDED` | 409 | 저장은 300개까지 할 수 있어요. 오래된 소식을 풀어 주세요. |
| `REACTION_RATE_LIMITED` | 429 | 잠시 뒤 다시 눌러 주세요. |

앱 쪽에서만 쓰는 코드 (서버 응답 없음): `AUTH_SIGN_IN_CANCELLED`(토스트 없음), `AUTH_SIGN_IN_FAILED`, `AUTH_PROVIDER_DELETE_FAILED`.

계약 예시 파일(`server/SB-Web/src/test/resources/contract/`, 서버 테스트가 실제 응답 키와 맞춤 + 앱 `tests/config/api-shape-contract.test.ts` 가 매퍼로 읽음): `articles-by-ids.json`, `article-like.json`, `article-like-state.json`, `auth-providers.json`, `auth-sign-in.json`, `me-state.json`, `me-saved-articles.json`.

## 7. 데이터 모델 (Flyway 한 파일, 지금 기준 다음 번호 `V0.19.0__add_retention_accounts_likes.sql`)

```sql
-- 앱 연 기기 수 코호트 (식별값 없음: 기기가 서울 날짜마다 1번 보냄)
create table app_open_daily (
    open_date        date        not null,   -- 서울 날짜
    first_opened_on  date        not null,   -- 기기 첫 실행 서울 날짜 (코호트)
    platform         varchar(16) not null,   -- ANDROID, IOS, WEB
    open_count       bigint      not null default 0,
    primary key (open_date, first_opened_on, platform)
);

-- 계정: Firebase uid 와 공급자만 (이름·이메일 없음)
create table account (
    id                 bigint generated by default as identity primary key,
    firebase_uid       varchar(128) not null unique,   -- Firebase 가 만든 임의 id (공급자 sub 아님)
    provider           varchar(16)  not null,          -- AccountProvider: APPLE, GOOGLE (마지막 로그인)
    alert_delivery_mode varchar(16) not null default 'DIGEST',
    digest_time        time         not null default '08:00',
    created_at         timestamptz  not null default now(),
    last_seen_at       timestamptz  not null default now(),
    deletion_notice_shown_at timestamptz
);
create table account_interest (
    account_id  bigint      not null references account (id) on delete cascade,
    kind        varchar(16) not null,   -- InterestKind: PRODUCT, FIELD, ECOSYSTEM
    code        varchar(64) not null,   -- catalog_tag.code
    primary key (account_id, kind, code)
);
create table account_saved_article (
    account_id  bigint      not null references account (id) on delete cascade,
    article_id  bigint      not null references article (id) on delete cascade,
    saved_at    timestamptz not null,
    primary key (account_id, article_id)
);
create table account_read_article (
    account_id  bigint      not null references account (id) on delete cascade,
    article_id  bigint      not null references article (id) on delete cascade,
    read_at     timestamptz not null,
    primary key (account_id, article_id)
);
-- 좋아요: 주인은 설치 id 해시 또는 계정 중 하나
create table article_like (
    id                    bigint generated by default as identity primary key,
    article_id            bigint      not null references article (id) on delete cascade,
    installation_id_hash  varchar(64),
    account_id            bigint references account (id) on delete cascade,
    created_at            timestamptz not null default now(),
    check ((installation_id_hash is null) <> (account_id is null))
);
create unique index ux_article_like_installation on article_like (article_id, installation_id_hash) where installation_id_hash is not null;
create unique index ux_article_like_account on article_like (article_id, account_id) where account_id is not null;
create index ix_article_like_created_at on article_like (created_at);

alter table push_device add column account_id bigint references account (id) on delete set null;
```

- `digest_time`·`alert_delivery_mode` 기본값은 `PushDevice` 기본값(`DEFAULT_DIGEST_TIME` 08:00, `AlertDeliveryMode.DIGEST`)과 같다.
- 가입·로그인·삭제·인증 실패 일별 건수는 `api_usage_daily` 에 묶음으로 (`ACCOUNT_SIGN_UP`, `ACCOUNT_SIGN_IN`, `ACCOUNT_DELETE`, `ACCOUNT_AUTH_FAILED`, `ACCOUNT_APPLE_REVOKE_FAILED`).
- develop 에 같은 번호가 먼저 생기면 다음 빈 번호로 올린다.

## 8. 화면 (시안 비교 후 확정)

시안: pro-ui-design HTML (레포 토큰·글꼴·Material Icons 사본, 실제 앱 렌더 아님). 라이트·다크 캡처는 #127 댓글.

| 묶음 | A안 (확정) | B안 | C안 | A안을 고른 이유 |
|---|---|---|---|---|
| (a) 상세 저장·좋아요 | 아래 고정 줄: 원문 보기 + 엄지·숫자 + 북마크 + 공유 | 좋아요는 제목 아래 알약 | 저장은 머리 오른쪽 | 행동이 한 줄에 모이고 스크롤해도 보임. 누른 자리에서 숫자·채움이 바로 바뀜. 지금 줄에서 아이콘 1개만 늘어남 |
| (b) 저장한 소식 | 한 줄 목록 + 행 오른쪽 채운 북마크(누르면 풀기, 되돌리기 토스트) + 빈 상태 그림 | 저장한 날로 묶음 | 전체·안 읽음 칩 + 길게 눌러 풀기 | 상세와 같은 북마크라 뜻이 바로 통함. 묶음 제목·칩 없이 짧음(오버하지 않기) |
| (c) 계정 | 더보기 맨 위 짧은 카드("기기를 바꿔도 이어 봐요" + 로그인) > 아래 시트(Apple·Google·방침 링크). 로그인 뒤 "계정" 묶음 + 맨 아래 "계정 관리"(로그아웃·계정 삭제) | 더보기 아래쪽 한 줄 | 머리 사람 아이콘 > 계정 전체 화면 | 이유와 버튼이 한 곳. 같은 시트를 저장 5건째 안내에도 그대로 씀 |

확정 화면 규칙:

- **상세 아래 줄** `SbBottomActionBar`: 주 버튼 원문 보기 > `SbCountIconButton`(새 부품: 아이콘 + 고정폭 숫자, `thumb-up-off-alt`/`thumb-up-alt`) > `SbIconButton` 북마크(`bookmark-border`/`bookmark`) > 공유. 링크 복사 아이콘은 빼고 확인된 정보 카드 끝에 "원문 링크 복사" 행(기존 `copyOriginalArticleLink`, 토스트).
- 좋아요·저장은 낙관적 갱신(누르면 바로 바뀌고, 실패하면 되돌리고 토스트 + 에러 코드). 햅틱 `SbHaptics` 가벼움.
- 저장 토스트: "저장했어요" + "저장한 소식 보기" 동작 (`showSbToast` 에 동작 칸이 없으면 부품에 추가). 풀기: "저장을 풀었어요" + "되돌리기".
- **저장한 소식 화면** `app/saved-articles.tsx`: `SbScreenHeader` "저장한 소식" > `SbArticleRow` compact(읽은 글은 `readLabel`) + 오른쪽 북마크 버튼 > 빈 상태 `SbEmptyState`(`state-feed-empty`, "저장한 소식이 없어요" / "소식 아래 북마크를 누르면 여기에 모여요"). 최신 저장순. 비로그인은 기기 목록 + `by-ids`, 로그인은 `/me/saved-articles`.
- **더보기**: 로그인 전 맨 위 `SbBriefCard` 류 카드(제목 "기기를 바꿔도 이어 봐요", 한 줄 "저장한 소식과 관심 기술을 계정에 남겨요", 주 버튼 "로그인") > 묶음 "내 소식": "저장한 소식" 행(오른쪽 개수). 로그인 뒤 카드 대신 묶음 "계정": "Google 계정으로 로그인했어요"/"Apple 계정으로 로그인했어요" 행 + "저장한 소식" 행, 맨 아래(앱 정보 위) 묶음 "계정 관리": 로그아웃, 계정 삭제(위험 색 `severityCritical`). 웹은 카드·계정 묶음 숨김.
- **로그인 시트** `SbBottomSheet`: 제목 "로그인", 한 줄 "저장한 소식과 관심 기술이 계정에 남아요", Apple 버튼(검정, 다크는 흰색) · Google 버튼(흰 바탕 테두리, 다크는 어두운 바탕) 같은 높이·모서리, 글자 "Apple로 계속하기"·"Google로 계속하기", 로고는 각 사 가이드 자산, 아래 "개인정보처리방침" 링크. 보이는 버튼은 `GET /api/v1/auth/providers` 순서대로: iOS 는 늘 Apple(위)·Google (4.8), Android 는 §3.6 플래그가 켜지기 전까지 Google 만.
- **로그인 안내 시트**: 같은 시트, 제목 "저장한 소식을 계정에 남길까요?", 한 줄 "로그인하면 기기를 바꿔도 이어 봐요", 두 버튼 + "나중에 할게요". 저장 5건째 또는 관심 기술 저장 직후 중 먼저 오는 때 **평생 1번** (`secbrief.loginPromptShown`).
- **계정 삭제 확인** `SbDialog`: 제목 "계정을 삭제할까요?", 본문 "저장한 소식, 관심 기술, 읽은 기록, 좋아요가 계정에서 바로 지워져요. 이 기기에 있는 사본은 남아요.", 취소(quiet) · 삭제하기(위험 색).
- 목록 카드에 좋아요 수·저장 표시는 넣지 않는다 (머리 줄을 늘리지 않음). 목록 길게 눌러 저장은 다음 단계.

## 9. 관리자 화면 (사이드바 "알림·사용자" 묶음)

| 화면 | 내용 |
|---|---|
| `/admin/retention` | ① 코호트 표: 첫 실행 주(또는 일) x 첫날 기기 수·D1·D7·D30 %, 플랫폼 거르기 ② 일 활성 기기 추이(최근 60일) ③ 일별 저장·저장 풀기·구독 알약 보임·누름·로그인 안내 보임·닫기 ④ 좋아요: 최근 7일 많은 기사 20개(제목·좋아요 수·브리핑 품질 #164 결과 링크), 일별 좋아요 수, 속도 제한 건수 ⑤ 알림 누름률 추이(기존 값 재사용) |
| 대시보드 카드 | "어제 앱 연 기기 N · 지난주 코호트 D1 N%" 한 줄, 누르면 `/admin/retention` |
| `/admin/accounts` | 계정 수(공급자별), 일별 가입·로그인·삭제·인증 실패, 알림 연결 기기 수, 2년 미접속 삭제 예정 수. 개인 찾기는 **계정 번호만** > 상세(가입일, 마지막 접속일, 공급자, 저장·관심 기술·읽음·좋아요 개수, 연결 기기 수, Firebase uid) > "계정 삭제"(사유 입력, 감사 기록 `AdminAuditController` 방식) |

## 10. 개인정보처리방침·스토어 선언에 더할 항목

`site/privacy.html` 시행일을 배포일로 바꾸고 아래를 반영한다. **1·2번은 이번 기능과 별개로 지금도 빠져 있다 (#149).**

1. **의견 보내기·버그 제보 (#149)**: 내용, 분류, 첨부 사진(선택), 회신 이메일(선택), 설치 id 의 SHA-256 해시(같은 기기 제보 묶기·남용 제한), 앱 버전·빌드·OS 버전·기기 모델·화면 경로·에러 코드·진단 정보. 보관 기간·삭제 요청 방법.
2. 알림 설정에 서버가 저장하는 값 갱신: 관심 기술, 받는 방식·시각, 방해 금지 시간, 논문 묶음 설정 (지금 방침은 "켠 알림 종류"만 적음).
3. **계정(선택)**: Apple·Google 로그인 시 Firebase 사용자 id(uid)·공급자 이름, 계정에 남기는 관심 기술·받는 방식·저장한 소식·읽은 소식(최근 500)·좋아요, 가입일·마지막 접속일. 목적: 기기 간 이어 보기. 보관: 삭제할 때까지, 2년 미접속이면 삭제.
4. **처리 위탁·국외 이전**: Google(Firebase Authentication, 미국) — Google 로그인 때 Firebase 가 공급자가 준 이메일·이름·사진을 사용자 기록에 보관, Apple(Sign in with Apple, 이메일 숨기기 가능). 기존 Expo·FCM·APNs 항목 유지.
5. **좋아요**: 비로그인은 설치 id 의 SHA-256 해시와 함께 저장, 로그인하면 계정으로 옮김. 기사별 좋아요 수는 앱에 공개(누가 눌렀는지는 공개 안 함).
6. **재방문 집계**: 첫 실행 날짜·플랫폼별 하루 열린 횟수만, 기기 식별값 없음.
7. 기기에 저장되는 정보 갱신: 저장한 소식, 읽은 기록, 설치 id, 첫 실행 날짜, 로그인 세션(Firebase SDK).
8. 삭제: 앱 > 더보기 > 계정 관리 > 계정 삭제, 또는 이메일 요청(계정 번호 없이도 처리 방법). Apple 연결 끊기 안내.
9. "회원가입과 로그인을 요구하지 않습니다" > "로그인 없이 모든 소식을 볼 수 있고, 원하는 경우에만 로그인해요" 로, "기기 식별값은 푸시 토큰 말고는 수집하지 않습니다" 문장 고치기.

스토어: App Store 개인정보 라벨(식별자: 사용자 id — 앱 기능, 사용 데이터: 제품 상호작용 — 분석·앱 기능, 연락처: 이메일 — 의견 보내기 선택 입력), 계정 삭제 URL. Play 데이터 보안 양식(같은 항목 + 계정 삭제 웹 주소 `delete-data.html`). 배포 전 갱신.

## 11. 구현 작업 목록 (서버·앱 병렬)

계약은 §6, 모델은 §7, 화면은 §8 이 원본이다. 서로 기다리지 않도록 계약 예시 JSON 을 서버가 먼저 커밋하지 않아도 앱은 §6 예시로 매퍼·테스트를 만든다 (서버 계약 파일이 들어오면 같은 파일을 읽게 맞춤).

### 11.1 서버

| # | 작업 | 파일 (예정) | 테스트 |
|---|---|---|---|
| S1 | 마이그레이션 | `SB-Web/.../db/migration/V0.19.0__add_retention_accounts_likes.sql` | Flyway 적용 통합 테스트(기존 Testcontainers) |
| S2 | 앱 열림 집계 | `SB-Domain-Member` `member.retention.AppOpenDaily`·`AppOpenDailyRepository`(upsert +1), `SB-Application` `application.retention.AppOpenRecordService`(날짜·플랫폼 검사), `SB-Web` `controller.AppOpenController` | 검사 규칙 단위, upsert 통합 |
| S3 | 사용 이벤트 | `ApiUsageGroup` 에 §2·§7 묶음 11개 + `ApiUsageKind` 2개(`RETENTION`, `ACCOUNT`), `controller.UsageEventController` | `ApiUsageGroupTest` 갱신, 모르는 type 무시 |
| S4 | 기사 묶음 | `ArticleController` `GET /by-ids` (최대 50, 숨김 제외, 요청 순서) | 컨트롤러 통합 + `articles-by-ids.json` 계약 |
| S5 | 설치 id 해시 공통화 | `FeedbackSubmissionPolicy` 의 SHA-256 을 `SB-Common` `InstallationIdHasher` 로 빼고 둘 다 사용 | 기존 의견 보내기 테스트 유지 |
| S6 | 좋아요 | `SB-Domain-Member` `member.reaction.ArticleLike`·`ArticleLikeRepository`, `SB-Application` `application.reaction.ArticleLikeService`·`ArticleLikeRateLimiter`(`FeedbackRateLimiter` 방식), `controller.ArticleLikeController`, 상세 응답 `likeCount` | 중복 누름 멱등, 속도 제한, 계정/설치 주인, `article-like*.json` 계약 |
| S7 | Firebase 토큰 검증 | `SB-Web` `config.FirebaseAuthProperties`(`secbrief.auth.firebase.project-id`), `auth.FirebaseIdTokenVerifier`(NimbusJwtDecoder + validator), `auth.SignedInAccountArgumentResolver`(`@SignedInFirebaseUser` 필수·선택 두 가지), build.gradle `spring-security-oauth2-jose`, `application.yml` `secbrief.auth.firebase.project-id: secbrief-515308`, `controller.AuthProviderController` + `SystemConfigService` 키 `authAppleOnAndroidEnabled`(관리자 설정 화면에 노출) | 테스트용 RSA 키로 만든 토큰: 정상, iss·aud·exp·alg·공급자 틀림, 헤더 없음. 공급자 목록: iOS 늘 둘, Android 플래그 0/1 |
| S8 | 계정·합치기 | `SB-Domain-Member` `member.account`(`Account`, `AccountProvider`, `AccountInterest`, `AccountSavedArticle`, `AccountReadArticle`, 저장소), `SB-Application` `application.account`(`AccountSignInService`, `DeviceStateMergePolicy`, `AccountStateService`, `AccountSavedArticleService`, `AccountSignOutService`, `AccountDeletionService`), `controller.AuthController`, `controller.MeController` | `DeviceStateMergePolicy` 단위(§4 표 각 줄), 로그인·로그아웃·삭제 통합, `auth-sign-in.json`·`me-*.json` 계약 |
| S9 | 알림 판정 연결 | `PushDevice.accountId`, `PushDeviceService` 등록 때 토큰이 있으면 연결·계정 값 반환, `AlertRoutingPolicy`·아침 요약이 계정 값 읽기 | `AlertRoutingPolicyTest` 에 계정 연결 기기 경우 추가 |
| S10 | 장기 미사용 삭제 | `SB-Web` `scheduler.InactiveAccountCleanupScheduler`(매일 1번, 2년) | 경계 날짜 단위 |
| S11 | 오류 코드 | `ErrorCode` 에 §6 6개 | - |
| S12 | 관리자 | `AdminRetentionController` + `templates/admin/retention.html`, `AdminAccountController` + `accounts.html`·`account-detail.html`, `fragments/admin-menu.html` 메뉴 2개, 대시보드 카드 | 화면 렌더 통합(빈 데이터·데이터 있음) |
| S13 | 방침·삭제 페이지 | `site/privacy.html`(§10), `site/delete-data.html` | 링크 확인 |

### 11.2 앱

| # | 작업 | 파일 (예정) | 테스트 |
|---|---|---|---|
| M1 | **먼저**: 패키지·네이티브 설정 | `npx expo install @react-native-firebase/app @react-native-firebase/auth expo-build-properties expo-apple-authentication expo-crypto react-native-nitro-google-signin react-native-nitro-modules`, `app.json` plugins·`ios.usesAppleSignIn`, `app.config.js` 에 `ios.googleServicesFile`(파일 있을 때만, Android 와 같은 방식. 비밀값·워크플로 단계는 이미 있음) | `npx expo prebuild` iOS·Android 성공, 실제 빌드 1번씩. 실패하면 멈추고 보고 |
| M2 | 앱 열림 보고 | `features/retention/app-open-report-effect.tsx`, `data/sources/app-open-source.ts`, 저장 키 `firstOpenedOn`·`lastAppOpenReportedOn` | 서울 날짜 하루 1번 단위 |
| M3 | 사용 이벤트 | `data/sources/usage-event-source.ts` (실패 무시), 알약·저장·안내에서 부름 | - |
| M4 | 저장(기기·계정) | `data/sources/saved-article-storage.ts`(`secbrief.savedArticles`, 300개), `data/sources/saved-article-source.ts`(by-ids, /me/saved-articles), `features/saved-articles/`(화면·`use-saved-articles`·뷰 상태), `app/saved-articles.tsx` | 300개 한도, 로그인/비로그인 분기, 빈 상태 |
| M5 | 상세 아래 줄 | 디자인 시스템 `SbCountIconButton` 추가, `article-detail-screen.tsx` 줄 교체, 링크 복사 행 이동, 토스트 동작 칸 | 아키텍처 규칙 테스트 통과 |
| M6 | 좋아요 | `data/sources/article-like-source.ts`, `data/mappers/article-like-mapper.ts`, `features/article-detail/use-article-like.ts`(낙관적 갱신) | 매퍼 계약 테스트 |
| M7 | Firebase 로그인 | `data/sources/firebase-auth-client.ts`(+ `.web.ts` 빈 구현, RNFirebase 는 여기서만 import), `apple-sign-in-client.ts`, `google-sign-in-client.ts`, `secbrief-api-client.ts` 에 인증 헤더(`/auth/`·`/me/` 와 좋아요·기기 등록), `data/sources/account-source.ts` | 아키텍처 규칙: RNFirebase·Google·Apple 패키지 import 는 이 파일들만 |
| M8 | 합치기 반영·동기화 | `features/account/`(`account-sign-in-service.ts`: 기기 상태 모으기 > sign-in > 기기 저장소 덮어쓰기, `account-state-sync-effect.tsx`: 시작·앞으로 올 때 `/me/state`, 읽음 묶어 보내기) | 덮어쓰기 단위, 계약 매퍼 |
| M9 | 더보기·시트·삭제 | `features/account/account-section.tsx`, `login-sheet.tsx`, `login-prompt-policy.ts`(5건째·관심 기술 저장 직후, 평생 1번), `auth-provider-source.ts`(§3.6 조회·실패 시 기본값), `account-deletion-flow.ts`, 결과 화면, 문구 `account-texts.ts` 한 곳 | 안내 정책 단위, 삭제 순서 단위(모의 클라이언트, Apple 철회 실패해도 진행), 공급자 기본값 단위 |
| M10 | 계약·문서 | `tests/config/api-shape-contract.test.ts` 에 §6 파일, `mobile/CLAUDE.md` 화면 표·규칙 갱신 | `npx tsc --noEmit`, `npx expo lint`, `npx jest` |

### 11.3 운영 (브라우저 에이전트)

§3.4 표의 "대기·확인 필요" 줄: A2·A3·F5b(Apple 2단계 인증 뒤), A1 프로비저닝 프로파일 재발급·서명 비밀값 갱신, F4·F6 확인. A2·A3·F5b 가 끝나면 Android 테스트 빌드로 Apple 로그인을 확인하고 `authAppleOnAndroidEnabled` 를 1 로 바꾼다. **iOS 로그인 기능 배포 전 A2·A3·F5b 완료 필수** (계정 삭제 때 Apple 토큰 철회).

## 12. 확인한 근거 (2026-12-01)

| 항목 | 확인 내용 | 근거 |
|---|---|---|
| App Store 4.8 | 제3자·소셜 로그인으로 주 계정을 만들면 **같은 조건의 다른 로그인**(이름·이메일만 수집, 이메일 숨기기 허용, 동의 없는 광고 추적 없음)을 함께 줘야 함. Sign in with Apple 이 조건을 채움. 예외 5개(자사 계정만 등)는 해당 없음 | https://developer.apple.com/app-store/review/guidelines/#login-services |
| App Store 5.1.1(v) | 계정 기능이 핵심이 아니면 로그인 없이 쓰게, 계정을 만들 수 있으면 앱 안 삭제 필수, 소셜 자격 철회 경로 필요 | 같은 문서 5.1.1(v) |
| Apple 토큰 검증 | 서명(`https://appleid.apple.com/auth/keys`, kid), nonce, `iss=https://appleid.apple.com`, `aud=client_id`, `exp` | https://developer.apple.com/documentation/signinwithapple/verifying-a-user |
| Apple 철회 | `POST https://appleid.apple.com/auth/revoke` (client_id, client_secret JWT, token, token_type_hint). 인가 코드는 1회용·5분 | https://developer.apple.com/documentation/signinwithapplerestapi/revoke-tokens , .../generate-and-validate-tokens |
| Google ID 토큰 | 공개키 `https://www.googleapis.com/oauth2/v3/certs`, `iss` = `accounts.google.com`/`https://accounts.google.com`, `aud` = 앱 클라이언트 id, `exp`. Java `GoogleIdTokenVerifier` | https://developers.google.com/identity/sign-in/android/backend-auth |
| Firebase ID 토큰 | RS256, kid, `aud`=프로젝트 ID, `iss=https://securetoken.google.com/<id>`, `exp`·`iat`·`auth_time`, `sub`=uid. JWK 주소 응답 확인(`max-age` 약 5시간) | https://firebase.google.com/docs/auth/admin/verify-id-tokens |
| Firebase Android Apple | Services ID + Return URL `https://<id>.firebaseapp.com/__/auth/handler` + 키·Team ID 를 Firebase Apple 공급자에 입력, `startActivityForSignInWithProvider` | https://firebase.google.com/docs/auth/android/apple |
| RNFirebase + Expo | config plugin, Expo Go 불가, `useFrameworks: "dynamic"`(v27 SPM 전용), Expo 58·RN 0.88 시험 | https://rnfirebase.io/ |
| RNFirebase 소셜 | Apple `OAuthProvider('apple.com').credential({idToken, rawNonce})`, `revokeToken` iOS 만(Android 무동작 — 27.2.0 네이티브 코드에서도 확인), Google 은 nitro 또는 google-signin | https://rnfirebase.io/auth/social-auth |
| expo-apple-authentication | SDK 58 ~58.0.3, iOS 전용, `usesAppleSignIn` + plugin, `requestedScopes` 기본 `[]`, `nonce` 입력 | https://docs.expo.dev/versions/v58.0.0/sdk/apple-authentication/ |
| Google 로그인 패키지 | Expo 가이드: nitro(Credential Manager) 또는 google-signin, 둘 다 개발 빌드 필요. google-signin 무료판은 폐기 예정 레거시 SDK | https://docs.expo.dev/guides/google-authentication/ , https://react-native-google-signin.github.io/docs/install |

## 13. 위험과 대응

| 위험 | 대응 |
|---|---|
| `useFrameworks: dynamic` 으로 다른 iOS 모듈 빌드 실패 | M1 에서 먼저 확인, 실패 시 중단·보고 |
| 서명 프로파일에 Sign in with Apple 이 없어 archive 실패 | A1 뒤 프로파일 재발급·비밀값 갱신을 배포 전 확인 |
| SHA-1 누락으로 Android Google 로그인 실패(`DEVELOPER_ERROR`) | Play 앱 서명 키·업로드 키 둘 다 등록, google-services.json 다시 받기 |
| Apple Services ID·키(A2·A3·F5b) 대기 | Android Apple 버튼 숨김(§3.6), iOS 로그인 배포 전 완료 필수 |
| Android 에서 Apple 토큰 철회 불가 | 결과 화면 안내, iOS 에서는 철회 |
| ID 토큰은 Firebase 사용자 삭제 뒤에도 만료(1시간)까지 유효 | `/me/**` 는 계정이 없으면 `ACCOUNT_NOT_FOUND`, 계정을 다시 만드는 곳은 `sign-in` 하나 |
| 익명 좋아요 부풀리기 | 속도 제한, 좋아요는 표시·운영 참고용(정렬에 쓰지 않음) |
| 배포 순서 | 서버 먼저 배포(새 API 는 추가만), 앱은 404 를 조용히 넘김 |
| 방침 미갱신 | S13 을 앱 배포 전 필수로 |

## 14. 하지 않는 것

- 로그인 필수, 이름·이메일 수집·표시, 공개 프로필·댓글·팔로우.
- 자체 세션·refresh 토큰, Firebase Admin SDK·서비스 계정 보관.
- 카카오 로그인, 공급자 연결(한 계정에 Apple·Google 둘 다), 저장한 글 알림, 목록 길게 눌러 저장, 목록 카드 좋아요 수.
- 광고·외부 분석 도구. 지표는 서버 건수 집계로만.
- 알림 종류·방해 금지 시간·논문 묶음의 계정 동기화.
