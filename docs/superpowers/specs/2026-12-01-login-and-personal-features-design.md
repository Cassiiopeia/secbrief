# 로그인과 개인 기능 설계 v2: Apple·Google·카카오, 로그인 필수 반응, 프로필 탭 (#127)

상태: **초안 (2026-12-01)**. 사장님 확인이 필요한 질문은 §17. 시안·요약: #127 댓글 7310369146 (6묶음 x A·B, 모두 A안 추천).
기준: `develop` a027e6c (v0.15.0), 2026-12-01.
앞선 문서: [`2026-12-01-retention-accounts-reactions-design.md`](2026-12-01-retention-accounts-reactions-design.md) (이하 "v1", 브랜치 `20261201_#127_기능추가_서버_앱_…_설계부터`, develop 미병합).
이 문서는 **v1 을 바탕으로 2026-12-01 사장님 결정을 반영해 바뀌는 부분**을 정한다. 여기 적지 않은 것(재방문 코호트 `app_open_daily`, 사용 이벤트 집계, `/admin/retention`, 장기 미사용 2년 삭제, 읽음 500건 등)은 v1 을 그대로 따른다.

> 진행 중 작업 주의: v1 기준 구현이 두 worktree 에 **커밋 안 된 상태로** 진행 중이다 (서버 `20261201_127_기능추가_…`, 앱 `20261201_127_앱_리텐션_로그인_저장_좋아요`). 이 문서가 승인되면 그 작업의 토큰 계층·익명 좋아요·기기 저장 부분을 §15 표대로 바꾼다. 나머지(계정·합치기·저장 목록·관리자·코호트)는 그대로 쓴다.

## 0. 사장님 결정 (2026-12-01, 바꾸지 않음)

| # | 결정 | v1 과 다른 점 |
|---|---|---|
| D1 | 로그인 공급자 **Apple, Google, 카카오** 3개 | v1 은 Apple·Google, 카카오는 다음 단계 |
| D2 | 로그인 화면에 **"최근 로그인"** 표시 (마지막으로 쓴 공급자) | 새로 추가 |
| D3 | **로그인 없이 저장 안 함.** 저장·좋아요·관심 있어요는 로그인 필요, 로그아웃 상태에서 누르면 로그인 시트 | v1 은 기기 저장·설치 id 익명 좋아요 |
| D4 | 로그인으로 가능한 기능은 전부 설계: 저장 목록, 좋아요, 관심 있어요(좋아요와 뜻이 달라야 함), 기기 관심 기술·알림 설정 계정 동기화(첫 로그인 때 동의 받고 옮김), 내 활동(저장·좋아요·관심·최근 본 소식), CVE 대응 기록(맞으면), 계정 삭제, 로그아웃, 방침 갱신 | 관심 있어요 새 정의, 최근 본 소식·대응 기록 추가 |
| D5 | 하단 **"더보기" 탭을 "프로필" 탭으로 바꿈.** 로그아웃 상태 = 로그인 안내(얻는 것), 로그인 상태 = 계정·저장·좋아요·관심·최근 본 소식(·대응 기록). 오른쪽 위 **톱니(⚙) > 설정 화면** (알림, 방해 금지, 문의, 약관, 앱 정보(버전·빌드), 수집 출처 요약 행 > 하위 화면, 계정: 로그아웃·계정 삭제) | v1 은 더보기 안에 계정 묶음 |
| D6 | 서비스 원칙 유지: 공개 출처만, 기사 본문 안 옮김, 모든 항목에 출처 링크, 오류 화면에 에러 코드, 해요체 | 같음 |

## 1. 목표 · 하지 않을 것 · 하면 안 되는 것

**목표**
1. 다시 열 이유: 나중에 읽을 목록(저장), 따라가는 사안의 새 소식(관심 있어요), 기기를 바꿔도 이어지는 관심 기술·알림 설정.
2. 국내 사용자가 가장 익숙한 카카오로 한 번에 로그인. iOS 는 Apple 을 함께 둔다 (App Store 4.8).
3. 계정 기능이 생겨도 **로그인 없이 모든 소식을 읽고 알림을 받는다** (App Store 5.1.1(v): 계정이 핵심이 아닌 기능은 로그인 없이).
4. 재방문 효과를 잰다 (v1 코호트 + 이번 반응 지표).

**하지 않을 것 (이번 범위 밖, §16 나중에)**
- 댓글·공개 프로필·팔로우(사람)·랭킹, 이름·이메일·사진 수집과 표시.
- 공급자 연결(한 계정에 둘 이상), 이메일 로그인, 웹(react-native-web) 로그인.
- 저장한 글 알림, 연속 방문 표시, 아침 요약 개인화 고도화.

**하면 안 되는 것**
- 로그인 강제 (읽기·알림 받기까지 막으면 5.1.1(v) 위반이고 지금 사용자를 잃는다).
- 로그아웃 사용자의 저장·좋아요·관심을 기기에 몰래 쌓기 (D3).
- 사용자가 남긴 대응 기록을 회사·제품 단위로 묶어 운영·외부에 보이기 (회사 내부 정보가 될 수 있음, 서비스 원칙 1).
- 공급자 토큰·식별자 원문을 로그·관리자 화면에 남기기.

## 2. 제약

| 제약 | 내용 |
|---|---|
| 앱 | Expo SDK 58, RN 0.88 (새 아키텍처), `expo prebuild` 로 네이티브 생성 (네이티브 폴더는 생성물). 로그인 패키지는 모두 **개발·스토어 빌드 필요, OTA 불가** |
| 패키지 | `npx expo install` 로만 넣는다 (SDK 패키지는 맞는 판, 그 밖은 최신) |
| 서버 | Spring Boot 3.5, Java 21, `/api/**` 는 지금 모두 `permitAll`, Security 는 관리자 폼 로그인 전용. 비밀값 암호화 `SecretCipher`(SB-Common) 있음 |
| 스토어 | App Store 4.8 (Apple 로그인 동반), 5.1.1(v) (앱 안 계정 삭제, 소셜 자격 철회), Play 계정 삭제 정책 (앱 안 + 웹 주소) |
| 카카오 | OIDC 를 켜야 ID 토큰이 나온다. 동의항목 없이 `openid` 만 쓰면 비즈 앱·검수 불필요. Android 는 키 해시 등록 필수 |
| 마이그레이션 | `server/CLAUDE.md`: `V{version.yml 버전}__설명.sql`. 단 지금 develop 최고 번호가 `V0.18.7` 이고 version.yml 은 `0.15.0` 이라 규칙 그대로면 번호가 거꾸로 간다 > §9.3 |

## 3. 반응 네 가지의 뜻 (겹치지 않게)

| 이름 | 대상 | 뜻 (사용자 말) | 누가 보나 | 로그인 | 결과 |
|---|---|---|---|---|---|
| **저장** | 기사 1건 | "나중에 다시 읽을래요" | 나만 | 필요 | 프로필 > 저장한 소식 |
| **좋아요** | 기사 1건 | "이 브리핑이 도움됐어요" (글의 질 평가) | 숫자만 공개 (상세), 누가 눌렀는지 비공개 | 필요 | 상세 숫자, 운영 품질 신호 (#164 품질 점검과 연결) |
| **관심 있어요** | **사안** (그 기사가 속한 같은 사건 묶음 #163, 없으면 기사 자체 + 기사의 CVE) | "이 일이 어떻게 되는지 계속 볼래요" | 나만 | 필요 | 프로필 > 관심 있는 사안, 새 소식 배지, (켜면) 후속 소식 알림 |
| 알림 받기 (#128, 지금 있음) | 태그 (제품·분야·생태계) | "이 기술 소식은 다 알려 주세요" | 나만 | **필요 없음** (기기 알림 설정) | 관심 기술 > 알림 |

- 좋아요는 **과거형 평가**, 관심 있어요는 **앞으로의 구독**이다. 좋아요를 눌러도 알림이 오지 않고, 관심 있어요는 숫자를 공개하지 않는다.
- 관심 있어요(사안) vs 알림 받기(태그): 사안은 "FortiOS CVE-2026-xxxx 건" 하나, 태그는 "FortiOS 전체". 상세에서 둘이 함께 보일 때 문구로 나눈다: 관심 있어요 "이 사안 따라가기" / 알림 받기 "FortiOS 소식 알림 받기".
- 알림 받기는 지금처럼 로그인 없이 기기에서 된다 (알림은 기기 기능). 로그인하면 계정과 동기화된다 (§8).

## 4. 접근 방식 (로그인 구조) — 3안

| | A. Firebase Auth 유지 + 카카오 OIDC 공급자 | B. Firebase Auth 유지 + 카카오는 서버가 커스텀 토큰 발급 | **C. 서버 자체 토큰 (★ 추천)** |
|---|---|---|---|
| 흐름 | 앱: 공급자 토큰 > Firebase `signInWithCredential` (카카오는 `OIDCAuthProvider('oidc.kakao')`) > Firebase ID 토큰 > 서버 JWKS 검증 | Apple·Google 은 A 와 같음. 카카오: 앱 > 서버(카카오 ID 토큰 검증) > Firebase Admin SDK `createCustomToken` > 앱 `signInWithCustomToken` | 앱: 공급자 ID 토큰 > 서버가 공급자 공개키로 직접 검증 > 서버가 access JWT + refresh 발급 |
| 필요한 것 | Firebase 를 **Identity Platform 으로 올려야** OIDC 공급자를 쓸 수 있음 (Blaze 요금제 필요) | 서버에 **Firebase 서비스 계정 비밀키** | 서버에 JWT 서명 키, Apple `.p8`(철회·Android 웹 흐름), 카카오 어드민 키(연결 끊기) |
| iOS 빌드 위험 | RNFirebase v27 `useFrameworks: "dynamic"` 필요 (다른 모듈 영향, v1 §13) | 같음 | **RNFirebase 불필요** > 위험 없음 |
| 계정 삭제 철회 | Apple 철회 iOS 만 (Android 불가), 카카오 연결 끊기는 앱에서 별도 | 같음 + Firebase 사용자 삭제 | **서버가 Apple 철회·카카오 연결 끊기를 플랫폼 상관없이** 처리, 관리자 삭제도 같은 경로 |
| 개인정보 | Google 로그인 시 Firebase 사용자 기록에 이메일·이름·사진이 남음 | 같음 | 우리 DB 에 식별자 해시만. 제3자(Firebase)에 사용자 기록 없음 |
| 경로 수 | 1 (Firebase) | 2 (Firebase + 서버) | 1 (서버) |
| 진행 중 작업 재사용 | 가장 많음 | 많음 | 계정·합치기·저장·관리자 그대로, **토큰 계층(서버 verifier, 앱 firebase-auth-client)만 교체** |
| 우리가 새로 책임지는 것 | 거의 없음 | 커스텀 토큰 발급 | refresh 회전·재사용 감지·세션 표, 공급자 3곳 키 관리 |

**추천: C.** 카카오를 넣는 순간 A·B 모두 "Firebase 만으로 끝" 이라는 v1 의 장점(서버 비밀값 없음)이 사라진다 (A 는 유료 전환, B 는 서비스 계정 비밀키). 비밀값을 어차피 서버에 둬야 한다면 공급자 3개를 한 경로로 검증하고, 계정 삭제 때 Apple 철회·카카오 연결 끊기를 서버에서 같은 방식으로 하는 C 가 가장 단순하다. RNFirebase 의 iOS `dynamic` 프레임워크 위험도 없어진다.
대가: refresh 회전·세션 관리를 우리가 만든다 (§5.3, 테스트로 고정). 사장님이 유료 전환을 받아들이고 진행 중 작업을 최대한 살리고 싶다면 A 가 차선이다.

## 5. 인증·토큰 설계 (C안)

### 5.1 한 줄 흐름

```
앱: 공급자 로그인(nonce 포함) > 공급자 ID 토큰 (+ Apple 은 authorizationCode)
앱 > 서버: POST /api/v1/auth/sign-in {provider, idToken, rawNonce, authorizationCode?, installationId, platform, pushToken?}
서버: 공급자 공개키로 검증 > (provider, subject) 로 계정 찾기/만들기 > access JWT(30분) + refresh(60일) 발급
앱: refresh 는 expo-secure-store, access 는 메모리. /me/** 에 Authorization: Bearer <access>
access 만료 > POST /api/v1/auth/refresh (회전) > 실패하면 로그아웃 상태로
```

### 5.2 공급자 토큰 검증 (서버, 공급자별 `ProviderIdTokenVerifier` 하나씩)

| 공급자 | 공개키 | `iss` | `aud` | nonce | 그 밖 |
|---|---|---|---|---|---|
| Apple | `https://appleid.apple.com/auth/keys` | `https://appleid.apple.com` | 번들 ID `kr.suhsaechan.secbrief` (iOS 네이티브) 또는 Services ID `kr.suhsaechan.secbrief.signin` (Android 웹 흐름) | 토큰 `nonce` = SHA-256(rawNonce) | `authorizationCode` 를 `https://appleid.apple.com/auth/token` 에 교환해 Apple refresh 토큰을 받아 **암호화 보관** (계정 삭제 때 `/auth/revoke`). client_secret 은 `.p8` 로 서명한 JWT |
| Google | `https://www.googleapis.com/oauth2/v3/certs` | `accounts.google.com` 또는 `https://accounts.google.com` | 웹 클라이언트 ID (Android Credential Manager `serverClientId`), iOS 클라이언트 ID | 패키지가 nonce 를 넘기면 검사, 아니면 생략 (토큰 수명 1시간 + 1회 사용 기록 `jti` 없음 > `iat` 5분 이내만 받음) | 이메일 claim 은 읽지 않고 버림 |
| 카카오 | OIDC 디스커버리 `https://kauth.kakao.com/.well-known/openid-configuration` 의 `jwks_uri` (구현 때 응답으로 확인, 문서 URL 확인 못 함) | `https://kauth.kakao.com` (고정) | **SDK 초기화에 쓴 앱 키 = 네이티브 앱 키** (카카오 문서: "Kakao SDK를 사용한 카카오 로그인의 경우, 해당 SDK 초기화 시 사용된 앱 키") | 토큰 `nonce` = rawNonce 그대로 (카카오는 받은 값을 넣음, 구현 때 확인) | `RS256`, `kid`. 동의항목 없음 > 닉네임·이메일 claim 없음 |

- 공통: `alg` 고정(RS256 / Apple ES 없음), `kid` 로 키 고르기, 키는 `Cache-Control` 만큼 캐시하고 모르는 `kid` 면 1번 다시 받기. `exp` 미래, `iat` 과거(시계 오차 60초).
- 구현: `spring-security-oauth2-jose` `NimbusJwtDecoder.withJwkSetUri(...)` + 공급자별 validator. 키 주소·aud 는 `secbrief.auth.providers.*` 설정 (aud 는 공개 값).
- 실패는 모두 401 `AUTH_PROVIDER_TOKEN_INVALID` (어떤 검사에서 떨어졌는지는 서버 로그에만: `[auth sign-in] rejected 401 : provider=KAKAO reason=AUD_MISMATCH`).

### 5.3 우리 토큰

| 항목 | 값 |
|---|---|
| access | JWT HS256, 30분. claims `iss=secbrief`, `aud=secbrief-app`, `sub=<account id>`, `sid=<session id>`, `iat`, `exp`. 서명 키 `SECBRIEF_AUTH_JWT_SECRET` (32바이트 이상, 서버 비밀값). 키 교체용 `kid` 머리 (지금 키 + 직전 키 둘 검증) |
| refresh | 불투명 무작위 32바이트(base64url). DB 에는 SHA-256 만. 60일, 쓸 때마다 **회전** (새 refresh 발급, 이전 것 무효) |
| 재사용 감지 | 이미 회전된 refresh 가 다시 오면 그 세션(`account_session` 1행) 전체를 끊는다 (탈취 신호). 단, 직전 refresh 가 **30초 안에** 다시 오면(앱 동시 요청) 같은 새 쌍을 한 번 더 돌려준다 |
| 세션 | 기기·로그인 1번 = `account_session` 1행. 로그아웃·계정 삭제·재사용 감지 = `revoked_at` |
| 앱 보관 | refresh: `expo-secure-store` (iOS Keychain `AFTER_FIRST_UNLOCK`, Android Keystore). access: 메모리만. 보관은 `data/sources/account-token-storage.ts` 한 곳 |
| 앱 갱신 | API 클라이언트가 401 `AUTH_TOKEN_EXPIRED` 를 받으면 refresh 1번(동시 요청은 한 번만 > 나머지는 기다림) 후 원 요청 재시도. refresh 실패 = 로그아웃 상태 + 토스트 "다시 로그인해 주세요 (AUTH_SESSION_EXPIRED)" |
| 서버 검증 | `/api/v1/me/**`, `/api/v1/auth/sign-out`: 필수. 반응 API: 필수. 기사·목록 공개 API: 토큰 있으면 `isSaved`·`isLiked`·`isFollowing` 칸을 채우고 없으면 비움 (`@SignedInAccount(required=false)`) |

### 5.4 공급자별 앱 처리 · 패키지

| 공급자 · 플랫폼 | 방식 | 패키지 (`npx expo install`) |
|---|---|---|
| Apple · iOS | 네이티브 `signInAsync({ requestedScopes: [], nonce: sha256(raw) })` > `identityToken`, `authorizationCode` | `expo-apple-authentication` (SDK 58, `ios.usesAppleSignIn: true`), `expo-crypto` |
| Apple · Android | **웹 흐름**: `expo-web-browser` `openAuthSessionAsync` 로 `appleid.apple.com/auth/authorize?client_id=<Services ID>&redirect_uri=https://api.secbrief.suhsaechan.kr/api/v1/auth/apple/web-callback&response_type=code id_token&response_mode=form_post&nonce=…&state=…` > Apple 이 서버로 POST > 서버가 검증·교환 후 1회용 `ticket`(60초) 을 만들어 `secbrief://auth/apple?ticket=…` 로 302 > 앱이 `POST /api/v1/auth/sign-in` `{provider:"APPLE", ticket}` | `expo-web-browser` (이미 있음) |
| Google · Android·iOS | 네이티브 Credential Manager / Google Sign-In SDK > ID 토큰 (aud = 웹 클라이언트 ID) | `react-native-nitro-google-signin` + `react-native-nitro-modules` (v1 에서 고른 것 그대로, Firebase 와 무관하게 클라이언트 ID 만 씀) |
| 카카오 · Android·iOS | 네이티브 SDK `login({ nonce })` (카카오톡 설치돼 있으면 카카오톡으로 바로, 없으면 카카오계정 웹) > `idToken` | `@react-native-kakao/core` + `@react-native-kakao/user` 3.2.0 (MIT, TurboModule = 새 아키텍처 지원, Expo config plugin `nativeAppKey`). `login()` 이 `nonce` 를 받고 `idToken` 을 돌려줌 (패키지 코드 확인) |

- **카카오 네이티브 SDK vs 웹 흐름**: 네이티브를 고른다. 카카오톡 간편 로그인(앱 전환 1번)이 국내 사용자에게 가장 빠르고, plugin 이 prebuild 로 URL 스킴·`LSApplicationQueriesSchemes`·Android 액티비티를 넣어 준다. 웹 흐름(`expo-web-browser` + REST API 키 + 서버 콜백)은 네이티브 빌드가 실패할 때의 대안으로만 남긴다 (그때는 REST API 키·client secret 이 추가로 필요).
- RNFirebase(`@react-native-firebase/*`), `expo-build-properties` 의 `useFrameworks: "dynamic"` 은 **넣지 않는다** (C안). Firebase 는 지금처럼 Android FCM(`google-services.json`)에만 쓴다.
- 새 패키지 `expo-secure-store` (refresh 보관).
- 공급자 패키지 import 는 `data/sources/{apple,google,kakao}-sign-in-client.ts` 3파일에서만 (아키텍처 규칙 테스트). 웹 빌드는 `.web.ts` 빈 구현 + 로그인 구역 숨김.
- nonce: 앱이 `expo-crypto` 로 32바이트 rawNonce 를 만들고, 서버에 rawNonce 를 함께 보낸다.

### 5.5 최근 로그인 (D2)

- 로그인 성공 때 기기에 `secbrief.lastSignInProvider` (`APPLE`·`GOOGLE`·`KAKAO`) 저장. **로그아웃·계정 삭제 뒤에도 남긴다** (다음 로그인 때 고르기 쉽게). 계정 삭제 결과 화면에서는 지운다 (삭제한 계정 흔적을 남기지 않음).
- 로그인 시트에서 그 공급자 버튼 오른쪽 위에 "최근 로그인" 작은 말풍선 배지. 버튼 순서는 바꾸지 않는다 (순서가 매번 바뀌면 헷갈림, Apple 은 4.8 상 다른 버튼과 같은 크기·위치 비중).
- 서버도 `account.last_provider` 를 갖지만 시트는 기기 값만 쓴다 (로그아웃 상태라 서버를 모름).

## 6. 로그인 게이트 (D3)

- 저장·좋아요·관심 있어요를 로그아웃 상태에서 누르면: 버튼 상태는 그대로 > 로그인 시트(제목 "로그인하고 저장해요" 처럼 누른 동작에 맞춘 한 줄) > 로그인 성공하면 **누른 동작을 이어서 실행**하고 토스트 ("저장했어요"). 취소하면 아무 일 없음.
- 동작 이어 하기: 게이트가 `pendingAction {kind: SAVE|LIKE|FOLLOW, articleId}` 를 메모리에만 들고 있다가 로그인 완료 뒤 1번 실행 (`features/account/sign-in-gate.ts`).
- 첫 로그인이면 이어 하기 전에 §8 옮기기 시트가 먼저 나온다 (옮기기 > 이어 하기 순서).
- 지표: `LOGIN_PROMPT_SHOWN`·`LOGIN_PROMPT_DISMISSED` + 어떤 동작에서 나왔는지 (`LOGIN_PROMPT_SHOWN_FROM_SAVE` 등, `api_usage_daily` 묶음).
- 알림 받기(#128 알약)·관심 기술 화면은 게이트를 걸지 않는다.

## 7. 프로필 탭 · 설정 (D5, 정보 구조)

```
(tabs)/profile   ← 지금 (tabs)/settings 자리. 탭 이름 "프로필", 아이콘 person
  머리: 제목 "프로필" + 오른쪽 ⚙ > /settings
  [로그아웃 상태]
    로그인 안내 카드: 그림 + "로그인하면 이렇게 쓸 수 있어요" + 얻는 것 3줄(번호 단계)
      1 저장한 소식을 어느 기기에서나 봐요
      2 관심 있는 사안에 새 소식이 오면 알려 드려요
      3 관심 기술과 알림 설정이 기기를 바꿔도 이어져요
      > [카카오로 계속하기] [Apple로 계속하기] [Google로 계속하기] (시트와 같은 버튼, 최근 로그인 배지)
    아래: 최근 본 소식 (기기 읽음 기록, 로그인 없이도 보임) — 사장님 확인 §17 Q8
  [로그인 상태]
    계정 머리: 공급자 로고 원형 + "카카오 계정" + "2026년 12월부터 함께했어요" (이름 없음, §17 Q7)
    숫자 줄 3칸: 저장 N · 좋아요 N · 관심 N (누르면 해당 목록)
    세그먼트: 저장 | 좋아요 | 관심 사안 (같은 화면 안에서 바꿔 봄, 결과가 같은 시야)
      저장: SbArticleRow compact + 오른쪽 채운 북마크
      좋아요: 같은 행 + 채운 엄지
      관심 사안: 사안 행(대표 제목, 기사 N건, "새 소식 2" 배지, 마지막 소식 날짜)
    최근 본 소식: 가로 줄 5개 > "모두 보기" (/profile/recent)
    (대응 기록: §11, 범위 확정 시 세그먼트 4번째)

/settings          ← 지금 더보기 내용 (다른 작업이 재사용 라우트로 정리 중)
  알림 (관심 기술, 받는 방식, 방해 금지, 논문 묶음)
  수집 출처: 요약 행 "공개 출처 N곳" > /settings/sources
  문의 · 의견 보내기, 약관 · 개인정보처리방침
  앱 정보: 버전 · 빌드
  계정 (로그인 상태만): 로그아웃, 계정 삭제(위험 색)
```

- 설정 라우트는 다른 작업이 만드는 재사용 라우트를 **그대로 마운트**한다 (톱니 > `router.push('/settings')`). 프로필은 설정 내용을 복사하지 않는다. 계정 묶음만 이 작업이 설정 라우트 맨 아래에 끼운다 (`AccountSettingsSection`).
- 지금 `(tabs)/settings` 로 오는 깊은 링크·알림 경로(`targetTab`, 공지 버튼 앱 경로 `NoticeAppRoutePolicy`)는 `/settings` 로 바꿔 잇는다 (서버 허용 경로 목록도 함께).
- 웹 빌드: 프로필 탭은 로그인 구역을 숨기고 최근 본 소식 + 톱니만.

## 8. 기기 데이터 > 계정 옮기기 (첫 로그인, 동의)

| 데이터 | 첫 로그인 (빈 계정) | 쓰던 계정에 다른 기기로 로그인 | 로그인 뒤 원본 |
|---|---|---|---|
| 관심 기술 (#93 알림 받기) | **동의하면** 기기 값 > 계정, 거절하면 계정 비어 있음 + 기기 값은 기기에 그대로 | 동의하면 합집합, 거절하면 계정 값으로 기기 덮어씀 | 계정 |
| 받는 방식·시각 | 동의하면 기기 값 | 계정 값 유지 | 계정 |
| 읽은 소식 (최근 본) | 동의하면 기기 최근 500 | 합집합 후 최근 500 | 계정 |
| 저장·좋아요·관심 | 기기에 없음 (D3) | - | 계정 |
| 알림 종류·방해 금지·논문 묶음·알림함 읽음 | 기기 (v1 과 같음) | 기기 | 기기 |

- **옮기기 시트** (첫 로그인 직후 1번, 기기에 옮길 값이 있을 때만): 제목 "이 기기 설정을 계정에 옮길까요?", 옮길 것 목록(관심 기술 N개, 받는 방식, 최근 본 소식 N건 — 값이 있는 줄만), [옮기기] [옮기지 않기]. 두 번째 기기 로그인은 "계정 설정과 합칠까요?" 같은 시트.
- 서버: `POST /api/v1/auth/sign-in` 은 계정만 만들고 `hasDeviceStateToMerge` 판단은 앱이 한다. 동의하면 `POST /api/v1/me/device-state-merge` (v1 `deviceState` 와 같은 모양) 한 트랜잭션. 거절하면 `GET /api/v1/me/state` 로 기기를 덮어씀.
- 합치기 규칙·`push_device.account_id` 연결·로그아웃 때 계정 값을 기기 행에 복사는 v1 §4 그대로.

## 9. 데이터 모델

### 9.1 v1 에서 바뀌는 표

```sql
-- 계정: 공급자 식별자는 해시만 (이름·이메일 없음)
create table account (
    id                        bigint generated by default as identity primary key,
    last_provider             varchar(16)  not null,      -- AuthProvider: APPLE, GOOGLE, KAKAO (마지막 로그인)
    alert_delivery_mode       varchar(16)  not null default 'DIGEST',
    digest_time               time         not null default '08:00',
    is_device_state_merged    boolean      not null default false,  -- 옮기기 시트 응답 여부 (첫 로그인 1번)
    created_at                timestamptz  not null default now(),
    last_seen_at              timestamptz  not null default now(),
    deletion_notice_shown_at  timestamptz
);
-- 공급자 신원 1개 = 1행 (이번엔 계정당 1개, 연결은 나중)
create table account_identity (
    id                         bigint generated by default as identity primary key,
    account_id                 bigint       not null references account (id) on delete cascade,
    provider                   varchar(16)  not null,     -- APPLE, GOOGLE, KAKAO
    subject_hmac               varchar(64)  not null,     -- HMAC-SHA256(서버 pepper, provider + ':' + sub)
    subject_encrypted          text,                      -- KAKAO 만: 연결 끊기 target_id (SecretCipher)
    provider_refresh_encrypted text,                      -- APPLE 만: /auth/revoke 용 Apple refresh 토큰 (SecretCipher)
    created_at                 timestamptz  not null default now(),
    unique (provider, subject_hmac)
);
-- 우리 refresh 세션
create table account_session (
    id                      bigint generated by default as identity primary key,
    account_id              bigint       not null references account (id) on delete cascade,
    refresh_token_hash      varchar(64)  not null unique,   -- SHA-256(지금 refresh)
    previous_token_hash     varchar(64),                    -- 직전 refresh (30초 동시 요청 허용·재사용 감지)
    rotated_at              timestamptz,
    platform                varchar(16)  not null,          -- ANDROID, IOS
    created_at              timestamptz  not null default now(),
    last_used_at            timestamptz  not null default now(),
    expires_at              timestamptz  not null,          -- 마지막 사용 + 60일
    revoked_at              timestamptz,
    revoke_reason           varchar(32)                     -- SIGN_OUT, ACCOUNT_DELETED, REUSE_DETECTED, ADMIN
);
create index ix_account_session_account on account_session (account_id);
-- Android Apple 웹 흐름 1회용 표 (60초)
create table auth_sign_in_ticket (
    ticket_hash      varchar(64)  primary key,
    account_identity_payload text not null,   -- 검증 끝난 sub·Apple refresh (SecretCipher), 교환 후 삭제
    expires_at       timestamptz  not null
);
-- 좋아요: 계정만 (설치 id 해시 주인 없음)
create table article_like (
    article_id  bigint      not null references article (id) on delete cascade,
    account_id  bigint      not null references account (id) on delete cascade,
    created_at  timestamptz not null default now(),
    primary key (article_id, account_id)
);
-- 관심 있어요: 사안 따라가기. 누른 기사로 저장, 사안(묶음)은 조회 때 article_story_member 로 찾음 (묶음이 합쳐지거나 나뉘어도 안전)
create table account_followed_article (
    account_id        bigint      not null references account (id) on delete cascade,
    article_id        bigint      not null references article (id) on delete cascade,
    followed_at       timestamptz not null default now(),
    last_checked_at   timestamptz not null default now(),   -- 이 시각 뒤 사안에 들어온 기사 = "새 소식"
    primary key (account_id, article_id)
);
```

- v1 그대로: `app_open_daily`, `account_interest`, `account_saved_article`(300개), `account_read_article`(500건), `push_device.account_id`.
- v1 에서 빠짐: `account.firebase_uid`, `article_like.installation_id_hash` (D3).
- 관심 있어요 "새 소식" = 그 기사의 사안(`article_story_member.story_id`)에 `last_checked_at` 뒤 들어온 기사 수 + 같은 `article_cve` 를 가진 새 기사 수 (사안이 없을 때). 관심 사안 목록을 열면 `last_checked_at` 갱신.
- 관심 상한 100개 (409 `FOLLOW_LIMIT_EXCEEDED`).

### 9.2 대응 기록 (범위 확정 시, §11)

```sql
create table account_cve_response (
    account_id   bigint      not null references account (id) on delete cascade,
    cve_id       varchar(32) not null,          -- CVE-YYYY-NNNN+
    status       varchar(16) not null,          -- CveResponseStatus: CHECKED 확인함, PATCHED 조치함, NOT_AFFECTED 해당 없음
    updated_at   timestamptz not null default now(),
    primary key (account_id, cve_id)
);
```
자유 입력 메모 칸은 두지 않는다 (회사 내부 정보가 들어갈 수 있음).

### 9.3 마이그레이션 파일 이름

- 규칙(`V{version.yml 버전}__`)과 실제 최고 번호(`V0.18.7` > version.yml `0.15.0`)가 어긋나 있다. Flyway 는 최고 번호보다 큰 번호만 적용하므로 **"규칙 번호와 지금 최고 번호 + 1 중 큰 쪽"** 을 쓴다.
- 진행 중 v1 작업의 `V0.19.0__add_retention_accounts_likes.sql` 이 아직 develop 에 없으므로, **병합 전에 그 파일을 §9.1 모양으로 고친다** (새 파일을 하나 더 만들지 않음).
- v1 파일이 먼저 develop 에 들어가면: `V0.19.1__switch_accounts_to_server_sessions_and_add_kakao.sql` (firebase_uid 제거·identity·session·ticket 추가, `article_like` 익명 행 삭제).
- 하위 이슈별 추가: 관심 있어요 `V0.19.2__add_followed_articles.sql`, 대응 기록 `V0.19.3__add_cve_response_records.sql` (들어가는 순서대로 다음 빈 번호).

## 10. API (v1 §6 에서 바뀌는 것)

공통: `ApiResponse.of`, 오류 `CustomException(ErrorCode)`, 시각 ISO-8601 UTC.

| API | 인증 | 요청 | 응답 |
|---|---|---|---|
| `GET /api/v1/auth/providers?platform=` | 없음 | - | `{"providers":["KAKAO","APPLE","GOOGLE"],"isAccountFeatureEnabled":true}` 표시 순서. 플래그로 공급자 끄기 (§14) |
| `POST /api/v1/auth/sign-in` | 없음 | `{"provider":"KAKAO","idToken":"…","rawNonce":"…","authorizationCode":null,"ticket":null,"installationId":"…","platform":"IOS","pushToken":null}` | `{"accessToken":"…","accessTokenExpiresAt":"…","refreshToken":"…","account":{"id":31,"provider":"KAKAO","isNewAccount":true,"isDeviceStateMerged":false}}` |
| `POST /api/v1/auth/refresh` | 없음 | `{"refreshToken":"…"}` | 위와 같은 토큰 3칸 (회전) |
| `POST /api/v1/auth/apple/web-callback` | Apple form_post | `code`, `id_token`, `state` | 302 `secbrief://auth/apple?ticket=…` (실패: `?error=AUTH_PROVIDER_TOKEN_INVALID`) |
| `POST /api/v1/auth/sign-out` | 필수 | `{"pushToken":null}` | 204 (세션 끊기 + v1 기기 연결 끊기) |
| `POST /api/v1/me/device-state-merge` | 필수 | v1 `deviceState` | v1 `mergedState` |
| `GET /api/v1/me/state` | 필수 | - | v1 + `"counts":{"saved":3,"liked":5,"followed":2,"followedWithNews":1}` |
| `PUT·DELETE /api/v1/me/saved-articles/{id}`, `GET /api/v1/me/saved-articles` | 필수 | v1 그대로 | v1 그대로 |
| `PUT·DELETE /api/v1/articles/{id}/like` | **필수** (v1 은 선택) | 본문 없음 | `{"articleId":12,"isLiked":true,"likeCount":13}` |
| `GET /api/v1/me/liked-articles` | 필수 | `?cursor=` | `{"items":[{"likedAt":"…","article":{카드}}],"nextCursor":null}` |
| `PUT·DELETE /api/v1/me/followed-articles/{id}` | 필수 | - | `{"articleId":12,"isFollowing":true,"storyId":88}` |
| `GET /api/v1/me/followed-stories` | 필수 | - | `{"items":[{"followedArticleId":12,"storyId":88,"title":"…","articleCount":6,"newArticleCount":2,"lastPublishedAt":"…","sourceName":"KISA 보호나라"}]}` (제목은 대표 기사 제목, 출처 링크는 상세에서) |
| `GET /api/v1/me/read-articles` | 필수 | `?limit=20` | 최근 본 소식 카드 목록 |
| `GET /api/v1/articles/{id}` | 선택 | - | v1 `likeCount` + 로그인 시 `"viewer":{"isSaved":true,"isLiked":false,"isFollowing":false}` (로그아웃이면 `viewer: null`) |
| `PUT /api/v1/me/cve-responses/{cveId}` | 필수 | `{"status":"PATCHED"}` | `{"cveId":"…","status":"PATCHED","updatedAt":"…"}` (§11 범위 시) |
| `DELETE /api/v1/me` | 필수 | - | 204 (§12) |

- v1 의 `POST /api/v1/articles/likes/state`·`installationId` 본문은 없앤다 (상세 `viewer` 칸으로 대신, 목록 카드에는 반응 표시 안 함).
- 새 오류 코드 (사용자 문구 해요체, 화면에 코드 함께):

| 코드 | HTTP | 문구 |
|---|---|---|
| `AUTH_TOKEN_MISSING` | 401 | 로그인이 필요해요. |
| `AUTH_TOKEN_EXPIRED` | 401 | (앱이 조용히 갱신, 화면에 안 보임) |
| `AUTH_TOKEN_INVALID` | 401 | 로그인 정보를 확인하지 못했어요. 다시 로그인해 주세요. |
| `AUTH_SESSION_EXPIRED` | 401 | 로그인이 끝났어요. 다시 로그인해 주세요. |
| `AUTH_PROVIDER_TOKEN_INVALID` | 401 | 로그인하지 못했어요. 다시 시도해 주세요. |
| `AUTH_PROVIDER_DISABLED` | 400 | 지금은 이 방법으로 로그인할 수 없어요. 다른 방법을 써 주세요. |
| `ACCOUNT_NOT_FOUND` | 404 | 계정을 찾지 못했어요. 다시 로그인해 주세요. |
| `SAVED_ARTICLE_LIMIT_EXCEEDED` | 409 | 저장은 300개까지 할 수 있어요. 오래된 소식을 풀어 주세요. |
| `FOLLOW_LIMIT_EXCEEDED` | 409 | 관심 사안은 100개까지 둘 수 있어요. |
| `REACTION_RATE_LIMITED` | 429 | 잠시 뒤 다시 눌러 주세요. |

- 앱 전용 코드: `AUTH_SIGN_IN_CANCELLED`(토스트 없음), `AUTH_SIGN_IN_FAILED`, `KAKAO_TALK_NOT_AVAILABLE`(웹 로그인으로 자동 넘어감, 표시 안 함).
- 계약 예시 JSON 은 v1 방식 (`server/SB-Web/src/test/resources/contract/` + 앱 `api-shape-contract.test.ts`).

## 11. CVE 대응 기록 (맞으면 넣는 기능)

- 어디: 기사 상세의 "확인된 정보 > CVE" 행 오른쪽 작은 칩 "대응 기록" > 시트에서 확인함 · 조치함 · 해당 없음 (한 번 누름 = 저장, 다시 누르면 풀기).
- 프로필 세그먼트 "대응 기록": CVE 별 상태 칩 + 그 CVE 대표 기사 제목·출처. 상태별 거르기.
- 연결: 관심 있어요와 묶어 "조치함" 이면 그 CVE 후속 알림을 끌지 묻지 않는다 (오버하지 않기).
- 판단: 보안 실무자에게 "어디까지 봤나" 를 남기는 강한 재방문 이유지만, 회사 자산의 조치 현황이라 **민감도가 높다**. 개인 계정에만, 메모 없음, 관리자 화면에는 건수만. 범위 포함 여부는 사장님 결정 (§17 Q5). 추천: **2단계** (로그인·반응이 안정된 뒤).

## 12. 계정 삭제 (C안이라 v1 보다 단순)

```
설정 > 계정 > 계정 삭제
  > 확인 화면 (전체 화면): 지워지는 것 목록(저장 N, 좋아요 N, 관심 N, 관심 기술, 최근 본 소식, 대응 기록 N)
     + "삭제하면 되돌릴 수 없어요" + 체크 "위 내용을 확인했어요" > [계정 삭제하기] (위험 색, 체크 전 비활성)
  > DELETE /api/v1/me
     서버 (한 트랜잭션 + 후처리):
       1 계정·반응·세션 삭제, push_device.account_id 비움 (계정 관심 기술은 기기 행에 복사해 알림 유지), 감사 기록
       2 후처리 (실패해도 1은 유지, 재시도 큐 3회): Apple refresh 로 /auth/revoke, 카카오 어드민 키로 /v1/user/unlink (target_id_type=user_id)
  > 앱: 토큰·최근 로그인 지움 > 결과 화면 "계정을 삭제했어요" (알림·기기 설정은 그대로)
```

- 다시 로그인 요구 없음 (Firebase 의 "최근 로그인" 제약이 없어짐). 대신 확인 체크 + 위험 색 버튼.
- 철회·연결 끊기 실패는 `api_usage_daily` `ACCOUNT_PROVIDER_REVOKE_FAILED` 로 세고 운영자 알림(V0.18.3 출처 상태 알림과 같은 방식)에 1줄.
- 관리자 삭제(`/admin/accounts`)도 같은 서비스 호출 > Firebase 콘솔 안내가 없어진다.
- 웹 삭제 경로 `site/delete-data.html`: 앱 안 경로 + 이메일 요청 (계정 번호를 몰라도 로그인 공급자·대략 가입일로 처리).

## 13. 관리자

| 화면 | v1 대비 |
|---|---|
| `/admin/accounts` | 공급자별 계정 수에 KAKAO, 활성 세션 수, 일별 refresh 재사용 감지 수, 철회·연결 끊기 실패 재시도 목록. 계정 상세에 세션 목록 + "모든 세션 끊기"(감사 기록). Firebase uid 칸 삭제 |
| `/admin/retention` | 반응 지표 추가: 일별 저장·좋아요·관심 있어요, 로그인 안내 > 로그인 전환율(동작별), 관심 사안 새 소식 > 열람 |
| `/admin/settings` | 플래그 4개 (§14) |
| 품질 연결 | 좋아요 많은 기사 20개 (v1), 관심 많은 사안 20개 |

## 14. 출시 · 기능 플래그

| 설정 키 (`SystemConfigService`, 관리자 화면) | 기본 | 뜻 |
|---|---|---|
| `accountFeaturesEnabled` | 0 | 1이면 앱이 저장·좋아요·관심 버튼과 프로필 로그인 구역을 보임 (`/auth/providers` 응답 `isAccountFeatureEnabled`) |
| `authKakaoEnabled` / `authGoogleEnabled` / `authAppleEnabled` | 1 | 공급자별 끄기 (장애 때) |
| `authAppleOnAndroidEnabled` | 0 | Android Apple 웹 흐름 (서버 콜백 확인 후 켬) |
| `followedStoryAlertEnabled` | 0 | 관심 사안 후속 소식 푸시 (P3) |

순서:
1. 서버 배포 (새 API 추가만, 플래그 0) > 운영에서 테스트 계정으로 3공급자 로그인·refresh·삭제 확인.
2. 앱 스토어 빌드 (프로필 탭 + 숨겨진 반응 버튼). 이전 서버가 404 면 조용히 넘김.
3. 방침·삭제 페이지·스토어 선언 갱신 후 `accountFeaturesEnabled=1`.
4. 1주 지표 확인 후 `followedStoryAlertEnabled`.
- 앱 배포(스토어 심사)는 사장님이 "배포해줘" 할 때만.

## 15. 진행 중 v1 작업에 주는 영향

| v1 작업 | 처리 |
|---|---|
| 서버 `FirebaseIdTokenVerifier`, `FirebaseTestTokens`, `firebase.project-id` 설정 | `ProviderIdTokenVerifier` 3개 + `AccountTokenService`(발급·회전) 로 교체. 테스트 RSA 키 방식은 그대로 씀 |
| `account.firebase_uid`, `article_like.installation_id_hash`, `likes/state` | §9.1 로 바꿈, 삭제 |
| `InstallationIdHasher` 공통화 (S5) | 의견 보내기에 그대로 씀 (좋아요에서만 안 씀) |
| 앱 `firebase-auth-client.ts(.web)`, RNFirebase·`expo-build-properties` 패키지, jest `moduleNameMapper` | 지움. `kakao-sign-in-client.ts`, `account-token-storage.ts` 추가 |
| 앱 `saved-article-storage.ts` (기기 저장) | 지움 (D3). 로그인 상태 캐시는 react-query 로 |
| 더보기 계정 카드·계정 묶음 | 프로필 탭 + 설정 계정 묶음으로 옮김 |
| `SbSignInButton` | 카카오(노랑 #FEE500 바탕, 검정 85% 글자, 카카오 가이드 로고) 추가 + 최근 로그인 배지 |
| 나머지 (코호트, by-ids, 저장 목록, 합치기 정책, 관리자, 장기 미사용) | 그대로 |

## 16. 하위 이슈로 나눔 (구현 추적용)

| # | 하위 이슈 | 들어가는 것 | 의존 |
|---|---|---|---|
| P1 #238 | 서버 자체 로그인 (Apple·Google·카카오 검증, access/refresh, 세션, 계정 삭제·철회) | §5, §9.1 계정·세션, §10 auth, §12 | 사장님 자격 증명 (§17) |
| P2 #239 | 앱 로그인 시트·최근 로그인·게이트·옮기기 시트 | §5.4·5.5·6·8 | P1 계약 |
| P3 #240 | 저장·좋아요·관심 있어요 (서버·앱, 상세·목록 버튼) | §3, §10 반응, 관심 새 소식 | P1 |
| P4 #241 | 프로필 탭 + 설정 라우트 마운트 (더보기 대체) | §7 | 설정 재사용 라우트 작업 |
| P5 #242 | 방침·삭제 페이지·스토어 선언 갱신 | §14 3단계, 아래 표 | P1~P3 내용 확정 |
| P6 #243 (2단계) | CVE 대응 기록 | §11 | 사장님 결정 Q5 |
| 나중 | 관심 사안 후속 알림 푸시, 저장한 글 알림, 공급자 연결, 연속 방문, 아침 요약 개인화 | - | - |

### 스토어 · 방침 · 콘솔

| 어디 | 할 일 |
|---|---|
| `site/privacy.html` | v1 §10 항목 + 카카오(주식회사 카카오, 카카오 로그인: 회원번호를 해시로만 보관·연결 끊기용 암호화 사본), Firebase Authentication 항목 삭제, 관심 있어요·좋아요·대응 기록, 세션(기기 보안 저장소의 로그인 토큰). "로그인 없이 모든 소식을 볼 수 있고, 저장·좋아요·관심 있어요는 로그인해야 써요" |
| Play 데이터 보안 | 수집: 사용자 ID(앱 기능, 선택), 앱 활동 > 앱 내 상호작용(저장·좋아요·관심·읽음, 앱 기능·분석), 전송 암호화, 삭제 요청 가능, 계정 삭제 웹 주소 `delete-data.html` |
| App Store 개인정보 라벨 | 식별자 > 사용자 ID (앱 기능, 사용자와 연결됨), 사용 데이터 > 제품 상호작용 (앱 기능·분석, 연결됨), 추적 없음. 계정 삭제 안내 |
| 카카오 디벨로퍼스 | 앱 만들기(이름 시큐브리프, 아이콘, 방침 URL), 플랫폼 Android(패키지 `kr.suhsaechan.secbrief` + **키 해시: Play 앱 서명 키·업로드 키·디버그 키**), iOS(번들 ID), 카카오 로그인 ON, **OpenID Connect ON**, 동의항목 없음 |
| Apple Developer | Services ID `kr.suhsaechan.secbrief.signin` 의 Return URL 에 `https://api.secbrief.suhsaechan.kr/api/v1/auth/apple/web-callback` 추가 (도메인 `api.secbrief.suhsaechan.kr`), App ID Sign in with Apple 확인(v1 A1) |
| Google Cloud (`secbrief-515308`) | OAuth 클라이언트 ID: 웹(서버 aud·Android serverClientId), iOS. Firebase 가 만든 것 재사용 가능 |
| 서버 비밀값 (`BACKEND_ENV_FILE`) | `SECBRIEF_AUTH_JWT_SECRET`, `SECBRIEF_AUTH_SUBJECT_PEPPER`, `SECBRIEF_AUTH_APPLE_PRIVATE_KEY`(.p8)·`KEY_ID`(BZ5866H77J)·`TEAM_ID`, `SECBRIEF_AUTH_KAKAO_ADMIN_KEY` |
| 앱 공개 값 (`app.config.js`) | 카카오 네이티브 앱 키(plugin `nativeAppKey`), Google 웹·iOS 클라이언트 ID |

## 17. 사장님만 답할 수 있는 질문

| # | 질문 | 추천 |
|---|---|---|
| Q1 | 로그인 구조: C(서버 자체 토큰, 진행 중 Firebase 토큰 계층 교체) / A(Firebase 유지, Identity Platform 유료 전환) | **C** |
| Q2 | 카카오 디벨로퍼스 앱 등록 + **네이티브 앱 키**(앱에 들어가는 공개 값), **어드민 키**(서버 비밀값) 전달. 키 해시용 Play 앱 서명 SHA-1 은 Play Console 에서 | 필요 |
| Q3 | Google OAuth 클라이언트 ID (웹·iOS): Firebase 프로젝트가 만든 것을 그대로 써도 되는지 | 재사용 |
| Q4 | Apple `.p8` 키(BZ5866H77J)를 서버 비밀값으로 두는 것 동의 + Services ID Return URL 추가 | 동의 |
| Q5 | CVE 대응 기록: 이번에 / 2단계 / 안 함 | **2단계** |
| Q6 | 좋아요 숫자: v1 대로 상세에 표시 유지? (로그인 필수가 되며 숫자가 작게 보일 수 있음) | 0이면 숫자 숨김, 1 이상 표시 |
| Q7 | 프로필 머리에 이름: 수집 안 함(공급자 + 가입 시기만) / 카카오 닉네임 동의항목 받기 / 앱에서 별명 정하기 | **수집 안 함** |
| Q8 | 최근 본 소식: 로그아웃 상태에서도 프로필에 보일지 (기기 읽음 기록) | 보임 (저장이 아니라 기록이라 D3 와 충돌 없음) |
| Q9 | 관심 사안 후속 알림 푸시 기본값 (켬/끔)과 하루 상한 | 계정별 켬, 사안당 하루 1번 |

## 18. 테스트 계획

| 층 | 테스트 |
|---|---|
| 서버 단위 | 공급자 verifier 3개: 테스트 RSA 키로 만든 토큰 — 정상, iss·aud·exp·alg·kid·nonce 틀림, 모르는 kid 1번 다시 받기. 토큰 회전: 정상 회전, 30초 안 동시 요청, 재사용 감지 세션 끊기, 만료. `DeviceStateMergePolicy` (§8 표 줄마다, 동의·거절). 관심 새 소식 계산(사안 있음·없음·CVE). 삭제 후처리 실패 재시도 |
| 서버 통합 | Flyway 적용(Testcontainers), sign-in > me > refresh > sign-out > 401, Apple web-callback > ticket 교환 1회용·60초, 삭제 후 모든 표 비움, 계약 JSON 일치, 관리자 화면 렌더(빈·있음) |
| 앱 단위 (jest) | 로그인 시트 공급자 순서·플래그·최근 로그인 배지, 게이트(로그아웃 누름 > 시트 > 로그인 > 동작 이어 하기 1번, 취소 시 없음), 401 갱신 단일 비행, 옮기기 시트 값 있는 줄만, 매퍼 계약 |
| 아키텍처 규칙 | 공급자 SDK import 는 sign-in-client 3파일만, `expo-secure-store` 는 token storage 한 곳만, 화면 하드코딩 색 금지(카카오 노랑은 토큰 `brandKakao*`) |
| 실기기 | iOS·Android 각각 3공급자 (카카오톡 설치·미설치), 로그아웃·재로그인 최근 로그인 배지, 두 기기 합치기, 계정 삭제 후 Apple 설정에서 연결 사라짐·카카오 연결된 서비스에서 사라짐, 라이트·다크 캡처 |
| 검증 명령 | 서버 `./gradlew compileJava` + 테스트, 앱 `npx tsc --noEmit`, `npx expo lint`, `npx jest`, `npx expo prebuild` iOS·Android |

## 19. 확인한 근거 (2026-12-01)

| 항목 | 내용 | 근거 |
|---|---|---|
| 카카오 ID 토큰 | `iss` `https://kauth.kakao.com` 고정, `aud` "Kakao SDK를 사용한 카카오 로그인의 경우, 해당 SDK 초기화 시 사용된 앱 키", RS256, nonce 지원. JWKS 주소는 문서에서 확인 못 함 > 디스커버리 응답으로 확인 | developers.kakao.com/docs/ko/kakaologin/rest-api, /utilize |
| 카카오 OIDC 켜기 | 앱 > 카카오 로그인 > 사용 설정 ON, OpenID Connect ON | /kakaologin/prerequisite |
| 카카오 연결 끊기 | `POST https://kapi.kakao.com/v1/user/unlink`, `Authorization: KakaoAK ${어드민 키}`, `target_id_type=user_id&target_id=` | /kakaologin/rest-api |
| 카카오 동의항목 | "회원 체계가 없거나 사용자 정보를 활용하지 않는 서비스는, 동의항목을 설정하지 않아도 됩니다" | /kakaologin/prerequisite |
| 카카오 Android 키 해시 | 네이티브 앱 키 플랫폼 등록에 키 해시 필수, 틀리면 `invalid android_key_hash…` | /app-setting/app |
| `@react-native-kakao/*` 3.2.0 | MIT, peer `expo >=52`, `react-native >=0.76`, `codegenConfig`(TurboModule), plugin 옵션 `nativeAppKey`, `login({nonce})` > `idToken`, `unlink()` | npm 패키지 코드 (2026-11-04) |
| App Store 4.8 · 5.1.1(v) · Apple 토큰 · Google 토큰 · nitro-google-signin · expo-apple-authentication | v1 §12 그대로 | v1 §12 |
| `expo-secure-store` | 58.0.3 | npm (2026-11-27) |

## 20. 위험

| 위험 | 대응 |
|---|---|
| 카카오 aud 를 REST 키로 잘못 잡음 | 설정에 허용 aud 목록, 실기기 첫 로그인 로그로 확인 |
| 카카오 키 해시 누락(Play 앱 서명 키) | 앱 서명·업로드·디버그 3개 등록을 P1 체크 항목으로 |
| refresh 회전 버그로 강제 로그아웃 | 30초 동시 요청 허용, 단일 비행, 지표 `AUTH_SESSION_EXPIRED` 일별 수 관리자 표시 |
| Apple 웹 콜백(form_post)이 Security CSRF 에 막힘 | 콜백 경로만 CSRF 제외, `state` 서명 검증 |
| 로그인 필수 반응으로 반응 수가 적음 | 게이트 전환율을 동작별로 보고 안내 문구 조정 |
| 진행 중 v1 작업과 충돌 | §15 표대로 한 번에 바꾸고, 바꾸기 전 v1 작업 세션과 순서 맞춤 |
