# 로그인과 개인 기능 설계 v2: Apple·Google·카카오, 로그인 필수 반응, 프로필 탭 (#127)

상태: **확정 (2026-12-01)**. 사장님 결정은 §0, 남은 사장님 입력값은 §17. 시안·요약: #127 댓글 7310369146 (6묶음 x A·B, 모두 A안 확정).
기준: `develop` a027e6c (v0.15.0), 2026-12-01.
앞선 문서: [`2026-12-01-retention-accounts-reactions-design.md`](2026-12-01-retention-accounts-reactions-design.md) (이하 "v1", 브랜치 `20261201_#127_기능추가_서버_앱_…_설계부터`, develop 미병합).
이 문서는 **v1 을 바탕으로 2026-12-01 사장님 결정을 반영해 바뀌는 부분**만 정한다. 여기 적지 않은 것(Firebase ID 토큰 검증, 재방문 코호트 `app_open_daily`, 사용 이벤트 집계, `/admin/retention`, 장기 미사용 2년 삭제, 읽음 500건, 합치기 규칙 등)은 v1 을 그대로 따른다.

> 진행 중 작업: v1 기준 구현이 두 worktree 에서 **커밋 안 된 상태로** 진행 중이다 (서버 `20261201_127_기능추가_…`, 앱 `20261201_127_앱_리텐션_로그인_저장_좋아요`). 결정 B 로 **그 작업은 거의 그대로 이어 간다.** 바꿀 곳은 §15 표뿐이다.

## 0. 사장님 결정 (2026-12-01, 바꾸지 않음)

| # | 결정 | v1 과 다른 점 |
|---|---|---|
| D1 | 로그인 공급자 **Apple, Google, 카카오** 3개 | v1 은 Apple·Google, 카카오는 다음 단계 |
| D2 | 로그인 화면에 **"최근 로그인"** 표시 (마지막으로 쓴 공급자) | 새로 추가 |
| D3 | **로그인 없이 저장 안 함.** 저장·좋아요·관심 있어요는 로그인 필요, 로그아웃 상태에서 누르면 로그인 시트 | v1 은 기기 저장·설치 id 익명 좋아요 |
| D4 | 로그인으로 가능한 기능 전부: 저장 목록, 좋아요, 관심 있어요(좋아요와 뜻이 다름), 관심 기술·알림 설정 계정 동기화(첫 로그인 때 동의 받고 옮김), 내 활동(저장·좋아요·관심·최근 본 소식), 계정 삭제, 로그아웃, 방침 갱신 | 관심 있어요 새 정의, 최근 본 소식 추가 |
| D5 | 하단 **"더보기" 탭 > "프로필" 탭.** 로그아웃 = 로그인 안내(얻는 것), 로그인 = 계정·저장·좋아요·관심·최근 본 소식. 오른쪽 위 **⚙ > 설정 화면** (알림, 방해 금지, 문의, 약관, 앱 정보(버전·빌드), 수집 출처 요약 행 > 하위 화면, 계정: 로그아웃·계정 삭제) | v1 은 더보기 안에 계정 묶음 |
| D6 | 서비스 원칙 유지: 공개 출처만, 기사 본문 안 옮김, 모든 항목에 출처 링크, 오류 화면에 에러 코드, 해요체 | 같음 |
| **D7** | **로그인 구조 = B: Firebase Auth 유지(Apple·Google), 카카오는 서버가 Firebase 커스텀 토큰 발급.** 서버가 Firebase 서비스 계정 키를 가짐 (운영 설정 비밀값, 레포에 두지 않음) | v1 은 서비스 계정 없음 |
| **D8** | **CVE 대응 기록 = 2단계로 미룸** (#243 열어 둠, `작업전`) | - |
| **D9** | 기본값: 좋아요 수 0이면 숨김 · 프로필에 이름 없음(로그인 방법 + 가입 시기만) · 최근 본 소식은 로그아웃 상태에서도 보임 · 관심 사안 후속 알림 기본 켬, 사안당 하루 1번 | - |

## 1. 목표 · 하지 않을 것 · 하면 안 되는 것

**목표**
1. 다시 열 이유: 나중에 읽을 목록(저장), 따라가는 사안의 새 소식(관심 있어요), 기기를 바꿔도 이어지는 관심 기술·알림 설정.
2. 국내 사용자가 가장 익숙한 카카오로 한 번에 로그인. iOS 는 Apple 을 함께 둔다 (App Store 4.8).
3. 계정 기능이 생겨도 **로그인 없이 모든 소식을 읽고 알림을 받는다** (App Store 5.1.1(v)).
4. 재방문 효과를 잰다 (v1 코호트 + 이번 반응 지표).

**하지 않을 것** (§16 나중에)
- 댓글·공개 프로필·팔로우(사람)·랭킹, 이름·이메일·사진 수집과 표시.
- 공급자 연결(한 계정에 둘 이상), 이메일 로그인, 웹(react-native-web) 로그인.
- 저장한 글 알림, 연속 방문 표시, 아침 요약 개인화 고도화, CVE 대응 기록(2단계 #243).

**하면 안 되는 것**
- 로그인 강제 (읽기·알림 받기까지 막으면 5.1.1(v) 위반).
- 로그아웃 사용자의 저장·좋아요·관심을 기기에 몰래 쌓기 (D3).
- Firebase 서비스 계정 키·카카오 어드민 키를 레포·앱·로그·관리자 화면에 두기.
- 공급자 토큰·카카오 회원번호 원문을 로그에 남기기.

## 2. 제약

| 제약 | 내용 |
|---|---|
| 앱 | Expo SDK 58, RN 0.88 (새 아키텍처), `expo prebuild`. 로그인 패키지는 모두 **개발·스토어 빌드 필요, OTA 불가** |
| 패키지 | `npx expo install` 로만 넣는다 |
| 서버 | Spring Boot 3.5, Java 21, `/api/**` 는 `permitAll`. 비밀값은 운영 설정 파일 `application-prod.yml`(Secret `APPLICATION_PROD_YML`)의 `secbrief.*` 키로만 (`server/CLAUDE.md`) |
| 스토어 | App Store 4.8 (Apple 로그인 동반), 5.1.1(v) (앱 안 계정 삭제, 소셜 자격 철회), Play 계정 삭제 정책 (앱 안 + 웹 주소) |
| 카카오 | OIDC 를 켜야 ID 토큰이 나온다. 동의항목 없이 `openid` 만 쓰면 비즈 앱·검수 불필요. Android 는 키 해시 등록 필수 |
| Firebase | 프로젝트 `secbrief-515308` (v1 §3.4 콘솔 설정 완료). 카카오는 Firebase 기본 공급자가 아니라 **커스텀 토큰**으로 넣는다 |
| 마이그레이션 | 규칙 `V{version.yml 버전}__` 인데 지금 최고 번호 `V0.18.7` > version.yml `0.15.0` > §9.3 |

## 3. 반응 네 가지의 뜻 (겹치지 않게)

| 이름 | 대상 | 뜻 (사용자 말) | 누가 보나 | 로그인 | 결과 |
|---|---|---|---|---|---|
| **저장** | 기사 1건 | "나중에 다시 읽을래요" | 나만 | 필요 | 프로필 > 저장 |
| **좋아요** | 기사 1건 | "이 브리핑이 도움됐어요" (글의 질 평가) | 숫자만 공개 (상세, **0이면 숨김**), 누가 눌렀는지 비공개 | 필요 | 상세 숫자, 운영 품질 신호 (#164) |
| **관심 있어요** | **사안** (같은 사건 묶음 #163, 없으면 기사 자체 + 기사의 CVE) | "이 일이 어떻게 되는지 계속 볼래요" | 나만 | 필요 | 프로필 > 관심 사안, 새 소식 배지, 후속 소식 알림(기본 켬, 사안당 하루 1번) |
| 알림 받기 (#128, 지금 있음) | 태그 (제품·분야·생태계) | "이 기술 소식은 다 알려 주세요" | 나만 | **필요 없음** | 관심 기술 > 알림 |

- 좋아요는 **과거형 평가**, 관심 있어요는 **앞으로의 구독**. 좋아요는 알림이 없고, 관심 있어요는 숫자를 공개하지 않는다.
- 상세에서 함께 보일 때 문구로 나눈다: 관심 있어요 "이 사안 따라가기" / 알림 받기 "FortiOS 소식 알림 받기".

## 4. 접근 방식 (로그인 구조) — 3안, **B 확정**

| | A. Firebase 유지 + 카카오 OIDC 공급자 | **B. Firebase 유지 + 카카오는 서버 커스텀 토큰 (확정)** | C. 서버 자체 토큰 |
|---|---|---|---|
| 흐름 | 앱: 공급자 토큰 > Firebase `signInWithCredential` (카카오는 `OIDCAuthProvider('oidc.kakao')`) | Apple·Google 은 v1 그대로. 카카오: 앱 > 서버(카카오 ID 토큰 검증) > Firebase Admin SDK `createCustomToken` > 앱 `signInWithCustomToken` | 앱: 공급자 ID 토큰 > 서버 직접 검증 > 서버 access JWT + refresh |
| 필요한 것 | Identity Platform 전환 (Blaze 요금제) | **서버에 Firebase 서비스 계정 키** | 서버 JWT 키, Apple `.p8`, 카카오 어드민 키 |
| 서버가 받는 토큰 | Firebase ID 토큰 1종 | **Firebase ID 토큰 1종** (카카오도 커스텀 토큰 로그인 후 Firebase ID 토큰) | 우리 토큰 |
| 세션·갱신 | Firebase SDK | **Firebase SDK** | 직접 구현 |
| 진행 중 v1 작업 | 거의 그대로 | **거의 그대로 + 카카오 경로 하나** | 토큰 계층 교체 |
| iOS 빌드 위험 | RNFirebase `useFrameworks: dynamic` (v1 M1 에서 확인) | 같음 | 없음 |

**사장님이 B 를 고른 이유**: 진행 중인 v1 구현(Firebase ID 토큰 검증, Apple·Google 로그인, 콘솔 설정 완료분)을 버리지 않고, 세션·토큰 갱신은 Firebase SDK 에 맡긴 채 카카오만 서버 경로 하나로 붙인다. 유료 전환(A)도, 자체 세션 구현(C)도 필요 없다. 대가는 서버에 Firebase 서비스 계정 키를 두는 것 하나이고, 이 키로 **관리자 계정 삭제 때 Firebase 사용자도 서버가 지울 수 있게 된다** (v1 의 "Firebase 콘솔에서 지워 주세요" 단계가 없어짐).

## 5. 인증 설계 (B)

### 5.1 한 줄 흐름

```
Apple·Google (v1 그대로):
  앱: 공급자 로그인 > Firebase signInWithCredential > Firebase ID 토큰
카카오 (새 경로):
  앱 > 서버: POST /api/v1/auth/kakao/nonce > { nonce, expiresInSeconds } (1회용, 10분)
  앱: 카카오 SDK login({ nonce: rawNonce = 서버 nonce }) > 카카오 ID 토큰
  앱 > 서버: POST /api/v1/auth/kakao/firebase-token { idToken, rawNonce }
  서버: 카카오 공개키로 검증 > uid "kakao:<회원번호>" 로 Firebase 커스텀 토큰 발급 (claims {"provider":"KAKAO"})
  앱: Firebase signInWithCustomToken(customToken) > Firebase ID 토큰
공통 (v1 그대로):
  앱 > 서버: POST /api/v1/auth/sign-in, /api/v1/me/** 에 Authorization: Bearer <Firebase ID 토큰>
  서버: Firebase 공개키(JWKS)로 검증 > uid 로 계정 찾기/만들기
```

- 세션 유지·ID 토큰 갱신은 v1 처럼 Firebase SDK 가 한다. 자체 refresh·`expo-secure-store` 없음.
- 커스텀 토큰은 1시간 유효, 1번 쓰고 버린다. 서버는 커스텀 토큰을 저장하지 않는다.

### 5.2 카카오 ID 토큰 검증 (서버 `KakaoIdTokenVerifier`)

| 항목 | 값 |
|---|---|
| 공개키 | OIDC 디스커버리 `https://kauth.kakao.com/.well-known/openid-configuration` 의 `jwks_uri` (문서에서 주소를 확인 못 함 > 구현 때 응답으로 확인해 설정값으로) |
| `iss` | `https://kauth.kakao.com` (고정) |
| `aud` | **네이티브 앱 키** (카카오 문서: "Kakao SDK를 사용한 카카오 로그인의 경우, 해당 SDK 초기화 시 사용된 앱 키") |
| `alg` | RS256, `kid` 로 키 고르기, 모르는 `kid` 면 1번 다시 받기 |
| nonce | 토큰 `nonce` = 서버가 발급한 rawNonce (카카오는 받은 값을 그대로 넣음, 구현 때 실기기로 확인). 교환 때 소비, 교환한 토큰 해시도 다시 받지 않음 |
| `exp`·`iat` | 미래·과거 (시계 오차 60초) |
| `sub` | 카카오 회원번호 (숫자 문자열) |

- 구현: `spring-security-oauth2-jose` `NimbusJwtDecoder.withJwkSetUri(...)` (v1 S7 에서 이미 넣음) + 카카오 validator.
- 실패: 401 `AUTH_PROVIDER_TOKEN_INVALID`, 서버 로그 `[auth kakao] rejected 401 : reason=AUD_MISMATCH` (토큰·회원번호 원문 없음).
- 속도 제한: 접속 주소·전체 기준 1분 20·600번 (nonce·교환 합산, 주소 상한에 걸린 요청은 전체에 안 셈) > 429 `AUTH_RATE_LIMITED`. 접속 주소는 내부 대역 프록시 기준(`forward-headers-strategy: native`).

### 5.3 Firebase 커스텀 토큰 · 서비스 계정

| 항목 | 값 |
|---|---|
| 라이브러리 | `com.google.firebase:firebase-admin` (Maven 최신 9.9.0, 2026-12-01). `SB-Web` 에만 의존 |
| uid | `kakao:` + 카카오 회원번호 (128자 이하). 계정 삭제 때 회원번호를 uid 에서 꺼내 카카오 연결 끊기에 씀 > 따로 저장하지 않음 |
| 개발자 claims | `{"provider":"KAKAO"}` > Firebase ID 토큰 안에 그대로 들어옴 |
| 서버 ID 토큰 검증 (v1 §3.3) 추가 | `firebase.sign_in_provider` 가 `custom` 이면 `provider` claim = `KAKAO` 이고 uid 가 `kakao:` 로 시작할 때만 `KAKAO`, 그 밖의 custom 은 거부 |
| 서비스 계정 | Google Cloud `secbrief-515308` > IAM > 서비스 계정 **`secbrief-auth-server`** 새로 만듦. 역할: **Firebase Authentication Admin** (`roles/firebaseauth.admin`) + 커스텀 토큰 서명용 **Service Account Token Creator** 는 불필요 (키 파일로 로컬 서명). FCM 발송 계정 `secbrief-push-sender` 와 섞지 않음 |
| 보관 위치 | 운영 설정 `application-prod.yml` (Secret `APPLICATION_PROD_YML` > NAS `/volume1/projects/secbrief/backend/config/application-prod.yml`) 의 `secbrief.auth.firebase.service-account-json` (JSON 원문을 한 줄 base64 로). **레포·이미지·로그에 없음**. 개발은 `application-dev.yml`(커밋 안 함) |
| 없을 때 | 서버는 뜨고 카카오 로그인만 503 `AUTH_PROVIDER_DISABLED` (`/auth/providers` 에서 KAKAO 빠짐), 계정 삭제의 Firebase 사용자 삭제는 건너뛰고 실패 건수만 셈 |
| 쓰는 곳 2개 | 카카오 커스텀 토큰 발급, 계정 삭제 때 `deleteUser(uid)` (모든 공급자) |

카카오 어드민 키도 같은 파일 `secbrief.auth.kakao.admin-key` 에 둔다 (계정 삭제 때 연결 끊기).

### 5.4 공급자별 앱 처리 · 패키지

| 공급자 · 플랫폼 | 방식 | 패키지 (`npx expo install`) |
|---|---|---|
| Apple · iOS | v1 그대로 (`expo-apple-authentication` > Firebase credential) | v1 M1 |
| Apple · Android | v1 그대로 (Firebase 웹 흐름, 플래그 `authAppleOnAndroidEnabled`) | v1 M1 |
| Google · Android·iOS | v1 그대로 (`react-native-nitro-google-signin`) | v1 M1 |
| **카카오 · Android·iOS** | 네이티브 SDK `login({ nonce })` (카카오톡 있으면 앱 전환, 없으면 카카오계정 웹) > `idToken` > 서버 커스텀 토큰 > `signInWithCustomToken` | **`@react-native-kakao/core` + `@react-native-kakao/user`** 3.2.0 (MIT, TurboModule, Expo plugin `nativeAppKey`) |

- 카카오 네이티브 앱 키는 공개 값이지만 단일 원본을 위해 앱 환경값 `EXPO_PUBLIC_KAKAO_NATIVE_APP_KEY` (mobile `ENV_FILE` 비밀값 > `.env`) 로 받아 `app.config.js` 가 plugin `nativeAppKey` 에 넣는다. 서버는 같은 키를 `secbrief.auth.kakao.native-app-key`(aud 검사)로 받는다.
- 카카오 SDK import 는 `data/sources/kakao-sign-in-client.ts` 한 파일만 (v1 의 apple·google 클라이언트와 같은 규칙 테스트).
- 웹 빌드: 로그인 구역 숨김 (v1).
- 웹 흐름(REST API 키 + 서버 콜백)은 쓰지 않는다. 네이티브 빌드가 막힐 때만 대안 (그때 REST API 키·client secret 필요).

### 5.5 최근 로그인 (D2)

- 로그인 성공 때 기기 `secbrief.lastSignInProvider` (`APPLE`·`GOOGLE`·`KAKAO`). 로그아웃 뒤에도 남기고, **계정 삭제 결과 화면에서 지운다**.
- 로그인 시트·프로필 로그인 버튼에서 그 공급자 버튼 오른쪽 위 "최근 로그인" 말풍선 배지. 버튼 순서는 카카오 > Apple > Google 고정, 같은 크기 (시안 ① A안).

## 6. 로그인 게이트 (D3)

- 로그아웃 상태에서 저장·좋아요·관심 있어요를 누르면: 버튼 상태 그대로 > 로그인 시트(누른 동작에 맞춘 제목 "로그인하고 저장해요") > 로그인 성공 > **누른 동작을 이어서 실행** + 토스트. 취소하면 아무 일 없음 (시안 ② A안).
- `features/account/sign-in-gate.ts`: `pendingAction {kind: SAVE|LIKE|FOLLOW, articleId}` 를 메모리에만 들고, 로그인 완료 뒤 1번 실행.
- 첫 로그인이면 §8 옮기기 시트가 먼저 (옮기기 > 이어 하기).
- 지표: `LOGIN_PROMPT_SHOWN_FROM_SAVE`·`_LIKE`·`_FOLLOW`, `LOGIN_PROMPT_DISMISSED` (`api_usage_daily`).
- v1 의 "저장 5건째 로그인 안내"(`login-prompt-policy.ts`)는 없앤다 (로그아웃 상태 저장이 없음).
- 알림 받기(#128)·관심 기술 화면은 게이트 없음.

## 7. 프로필 탭 · 설정 (D5)

```
(tabs)/profile   ← (tabs)/settings 자리. 탭 이름 "프로필", 아이콘 person
  머리: 제목 "프로필" + 오른쪽 ⚙ > /settings
  [로그아웃]
    로그인 안내 카드: 그림 + "로그인하면 이렇게 써요" + 번호 3줄
      1 저장한 소식을 어느 기기에서나 봐요
      2 관심 있는 사안에 새 소식이 오면 알려요
      3 관심 기술·알림 설정이 이어져요
      > 카카오 · Apple · Google 버튼 (최근 로그인 배지)
    최근 본 소식 (기기 읽음 기록, D9)
  [로그인]
    계정 머리: 공급자 로고 원형 + "카카오 계정" + "2026년 12월부터 함께했어요" (이름 없음, D9. 시점은 Firebase 사용자 생성 시각, #241)
    숫자 3칸: 저장 · 좋아요 · 관심 사안(새 소식 배지)
    세그먼트: 저장 | 좋아요 | 관심 사안 (같은 화면에서 바로 목록)
      관심 사안 목록 바로 위: "새 소식 알림" 스위치 (PUT /api/v1/me/followed-story-alert, #241)
    최근 본 소식: 가로 5개 > "모두 보기" (/profile/recent)

/settings   ← 이전 더보기 내용 (탭 밖 스택 화면 app/settings.tsx, 출처는 요약 행 > 하위 화면)
  알림 · 수집 출처 · 문의 · 약관 · 앱 정보(버전·빌드)
  계정 (로그인 상태만): 로그아웃, 계정 삭제(위험 색)   ← AccountSettingsSection
```

- 설정 내용은 `SettingsSections` 하나다. 프로필은 설정 내용을 복사하지 않는다.
- 관심 사안 새 소식 알림 값의 원본은 계정 하나(`useFollowedStoryAlert`)다. 설정의 알림 묶음에 같은 항목을 두게 되면 같은 훅을 쓴다.
- 경로 `/settings` 는 그대로라 깊은 링크·공지 버튼 앱 경로(`NoticeAppRoutePolicy`)는 바뀌지 않는다. 서버는 관리자 화면의 이름만 "설정"으로 바꾼다.
- v1 의 "더보기 맨 위 로그인 카드·계정 묶음·저장한 소식 행"은 프로필 탭으로 옮긴다. `saved-articles` 화면은 프로필 세그먼트로 흡수.

## 8. 기기 데이터 > 계정 옮기기 (첫 로그인, 동의)

| 데이터 | 첫 계정 (옮기기에 답한 적 없음) | 쓰던 계정에 다른 기기로 | 로그인 뒤 원본 |
|---|---|---|---|
| 관심 기술 (#93) | 동의하면 기기 값 > 계정. 거절하면 계정 값으로 기기를 맞추고, 로그아웃 때 보관한 기기 값 복원 | 동의하면 합집합, 거절하면 계정 값으로 기기 덮어씀 | 계정 |
| 받는 방식·시각 | 동의하면 기기 값, 거절은 위와 같음 | 묻지 않음 (계정 값 유지) | 계정 |
| 읽은 소식 (최근 본) | 동의하면 기기 최근 500, 거절은 위와 같음 | 합집합 후 최근 500 | 계정 |
| 저장·좋아요·관심 | 기기에 없음 (D3) | - | 계정 |
| 알림 종류·방해 금지·논문 묶음·알림함 읽음 | 기기 (v1) | 기기 | 기기 |

- **옮기기 시트** (시안 ⑤ A안): 계정에 없는 기기 값이 있을 때만, 그 줄만 보여 줌. 첫 계정과 쓰던 계정은 제목만 다름 ("이 기기 설정을 계정에 옮길까요?" / "계정 설정과 합칠까요?"). 첫 계정은 거절해도 로그아웃 때 돌아온다는 안내 한 줄.
- 서버 변경 없음: `POST /api/v1/auth/sign-in` 은 `deviceState` 없이 부르고, `POST /api/v1/me/device-state-merge` 에 값이 있으면 옮기기, 없으면 옮기지 않기. `account.is_device_state_merge_answered` 가 첫 계정 판단.

## 9. 데이터 모델 (v1 §7 에서 바뀌는 것만)

### 9.1 변경

```sql
-- account: v1 그대로 + 공급자에 KAKAO, 옮기기 응답 여부
--   provider: AccountProvider APPLE, GOOGLE, KAKAO (마지막 로그인)
--   firebase_uid: Apple·Google 은 Firebase 가 만든 id, 카카오는 'kakao:<회원번호>'
alter table account add column is_device_state_merge_answered boolean not null default false;  -- 옮기기 시트 응답 (첫 로그인 1번)

-- article_like: 계정만 (D3). v1 의 installation_id_hash 열·부분 유니크 인덱스·check 제약 없음
create table article_like (
    article_id  bigint      not null references article (id) on delete cascade,
    account_id  bigint      not null references account (id) on delete cascade,
    created_at  timestamptz not null default now(),
    primary key (article_id, account_id)
);
create index ix_article_like_created_at on article_like (created_at);

-- 관심 있어요: 사안 따라가기. 누른 기사로 저장, 사안은 조회 때 article_story_member 로 찾음 (묶음이 합쳐지거나 나뉘어도 안전)
create table account_followed_article (
    account_id        bigint      not null references account (id) on delete cascade,
    article_id        bigint      not null references article (id) on delete cascade,
    followed_at       timestamptz not null default now(),
    last_checked_at   timestamptz not null default now(),   -- 이 시각 뒤 사안에 들어온 기사 = "새 소식"
    last_alerted_on   date,                                 -- 서울 날짜, 사안당 하루 1번 알림 (D9)
    primary key (account_id, article_id)
);
-- account 의 관심 사안 알림 켬 (D9 기본 켬)
alter table account add column is_followed_story_alert_enabled boolean not null default true;
```

- 그대로: `app_open_daily`, `account`(나머지 열), `account_interest`, `account_saved_article`(300개), `account_read_article`(500건), `push_device.account_id`.
- 카카오 회원번호는 따로 저장하지 않는다 (uid 안에 있음, Firebase 와 우리 DB 둘 다 같은 값).
- "새 소식" = 사안(`article_story_member.story_id`)에 `last_checked_at` 뒤 들어온 기사 수, 사안이 없으면 같은 `article_cve` 를 가진 새 기사 수. 관심 사안 목록을 열면 `last_checked_at` 갱신. 상한 100개 (409 `FOLLOW_LIMIT_EXCEEDED`).
- 후속 알림: 새 기사가 사안에 들어올 때(`StoryAssignment` 후) 그 사안을 따라가는 계정의 연결 기기로 `FOLLOWED_STORY_UPDATE` 푸시, `last_alerted_on` 이 오늘이면 건너뜀, 방해 금지 시간은 기존 규칙(모아서 보냄).

### 9.2 마이그레이션 파일 이름

- 규칙(`V{version.yml 버전}__`)과 실제 최고 번호(`V0.18.7` > version.yml `0.15.0`)가 어긋나 있다. **"규칙 번호와 지금 최고 번호 + 1 중 큰 쪽"** 을 쓴다.
- 진행 중 v1 의 `V0.19.0__add_retention_accounts_likes.sql` 은 develop 에 없으므로 **병합 전에 그 파일 안에서** §9.1 변경(article_like 계정만, `is_device_state_merge_answered`)을 반영한다. 새 파일 안 만듦.
- 관심 있어요는 #240 에서 `V0.19.1__add_followed_articles.sql` (그때 다음 빈 번호).
- 대응 기록(2단계 #243)은 그때 다음 빈 번호.

## 10. API (v1 §6 에서 바뀌는 것만)

| API | 인증 | 요청 | 응답 |
|---|---|---|---|
| `GET /api/v1/auth/providers?platform=` | 없음 | - | `{"providers":["KAKAO","APPLE","GOOGLE"],"isAccountFeatureEnabled":true}` 표시 순서. 서비스 계정·카카오 키 없거나 `authKakaoEnabled=0` 이면 KAKAO 빠짐 |
| **`POST /api/v1/auth/kakao/nonce`** | 없음 | - | `{"nonce":"…","expiresInSeconds":600}` |
| **`POST /api/v1/auth/kakao/firebase-token`** | 없음 | `{"idToken":"…","rawNonce":"…"}` | `{"customToken":"…"}` |
| `POST /api/v1/auth/sign-in` | Firebase ID 토큰 | v1 에서 `deviceState` 를 **선택**으로 | v1 + `account.provider` 에 `KAKAO`, `account.isDeviceStateMergeAnswered` |
| `POST /api/v1/push-devices/unlink` | 없음 (해제 키) | `{"pushToken":"…","unlinkKey":"…"}` | 늘 204 (틀린 키·연결 없음 포함, 불일치는 로그·집계). 계정 연결 기기의 비로그인 설정 요청은 읽기 전용. 해제 키는 연결할 때(`sign-in`·로그인 상태 `PUT /push-devices` 응답 `unlinkKey`) 발급, 다른 계정 연결 기기의 로그인 등록은 409 |
| `POST /api/v1/me/device-state-merge` | 필수 | v1 `deviceState` | v1 `mergedState` |
| `GET /api/v1/me/state` | 필수 | - | v1 + `"counts":{"saved":3,"liked":5,"followed":2,"followedWithNews":1}`, `"isFollowedStoryAlertEnabled":true` |
| `PUT·DELETE /api/v1/articles/{id}/like` | **필수** (v1 은 선택) | 본문 없음 | `{"articleId":12,"isLiked":true,"likeCount":13}` |
| `GET /api/v1/me/liked-articles` | 필수 | `?cursor=` | `{"items":[{"likedAt":"…","article":{카드}}],"nextCursor":null}` |
| `PUT·DELETE /api/v1/me/followed-articles/{id}` | 필수 | - | `{"articleId":12,"isFollowing":true,"storyId":88}` |
| `GET /api/v1/me/followed-stories` | 필수 | - | `{"items":[{"followedArticleId":12,"storyId":88,"title":"…","articleCount":6,"newArticleCount":2,"lastPublishedAt":"…","sourceName":"KISA 보호나라"}]}` |
| `PUT /api/v1/me/followed-story-alert` | 필수 | `{"isEnabled":false}` | 같은 모양 |
| `GET /api/v1/me/read-articles` | 필수 | `?limit=20` | 최근 본 소식 카드 목록 |
| `GET /api/v1/articles/{id}` | 선택 | - | v1 `likeCount` + 로그인 시 `"viewer":{"isSaved":true,"isLiked":false,"isFollowing":false}` (로그아웃이면 `null`). 앱은 `likeCount` 0이면 숫자 숨김 |

- v1 에서 없애는 것: `POST /api/v1/articles/likes/state`, 좋아요 본문 `installationId` (D3), 앱 기기 저장 목록 + `by-ids` 를 쓰던 비로그인 저장 화면.
- `GET /api/v1/articles/by-ids` 는 최근 본 소식(로그아웃, 기기 읽음 기록)에 계속 쓴다.
- 새 오류 코드 (v1 6개에 더함):

| 코드 | HTTP | 문구 (해요체) |
|---|---|---|
| `AUTH_PROVIDER_TOKEN_INVALID` | 401 | 로그인하지 못했어요. 다시 시도해 주세요. |
| `AUTH_PROVIDER_DISABLED` | 503 | 지금은 이 방법으로 로그인할 수 없어요. 다른 방법을 써 주세요. |
| `AUTH_RATE_LIMITED` | 429 | 잠시 뒤 다시 시도해 주세요. |
| `FOLLOW_LIMIT_EXCEEDED` | 409 | 관심 사안은 100개까지 둘 수 있어요. |

- 앱 전용: `AUTH_SIGN_IN_CANCELLED`(토스트 없음), `AUTH_SIGN_IN_FAILED`, `AUTH_PROVIDER_DELETE_FAILED`(v1).
- 계약 예시 JSON 추가: `auth-kakao-firebase-token.json`, `me-followed-stories.json`, `me-liked-articles.json` (v1 방식).

## 11. CVE 대응 기록 — 2단계 (D8)

이번 범위 밖. #243 에 설계 메모만 남긴다: 로그인 사용자만, CVE 별 상태 3개(확인함·조치함·해당 없음), 메모 없음(회사 내부 정보 방지), 관리자 화면에는 건수만, 상세 CVE 행 칩 + 프로필 세그먼트.

## 12. 계정 삭제 (v1 §5 에서 바뀌는 것)

```
설정 > 계정 > 계정 삭제
  > 확인 화면 (시안 ⑥ A안): 지워지는 개수(저장·좋아요·관심) + 관심 기술·최근 본 소식 + "위 내용을 확인했어요" 체크 > [계정 삭제하기] 위험 색
  > iOS Apple 계정이면: Apple 다시 로그인 > revokeToken(authorizationCode)   (v1 그대로, 실패해도 계속)
  > DELETE /api/v1/me
     서버: 계정·반응·세션 데이터 삭제, push_device.account_id 비움(계정 관심 기술은 기기 행에 복사), 감사 기록
     후처리 (실패해도 삭제는 유지, 3번 재시도, 실패 건수 ACCOUNT_PROVIDER_REVOKE_FAILED):
       - 카카오 계정: POST https://kapi.kakao.com/v1/user/unlink (KakaoAK <어드민 키>, target_id_type=user_id, target_id=uid 의 회원번호)
       - 모든 계정: Firebase Admin deleteUser(uid)
  > 앱: Firebase signOut, 최근 로그인 지움 > 결과 화면 "계정을 삭제했어요"
     "카카오 연결도 함께 끊었어요" (카카오만) 는 서버 연결 끊기 구현(#273 뒤) 때 넣음. 지금 화면에는 없음 (#241)
```

- v1 과 다른 점: Firebase 사용자 삭제를 **서버가** 한다 (서비스 계정). 그래서 Google·카카오는 다시 로그인 없이 삭제된다. Apple(iOS)만 철회용 `authorizationCode` 를 받으려고 다시 로그인한다.
- Android 에서 Apple 계정 철회 불가 + 안내 한 줄은 v1 그대로.
- 관리자 삭제(`/admin/accounts`)도 같은 서비스 > "Firebase 콘솔에서 uid 를 지워 주세요" 안내 없어짐.

## 13. 관리자 (v1 §9 에 더함)

| 화면 | 더하는 것 |
|---|---|
| `/admin/accounts` | 공급자별 수에 KAKAO, 카카오 커스텀 토큰 발급·거부 일별 수, 철회·연결 끊기·Firebase 삭제 실패 재시도 목록 |
| `/admin/retention` | 일별 저장·좋아요·관심 있어요, 동작별 로그인 안내 > 로그인 전환, 관심 사안 알림 보냄·누름, 관심 많은 사안 20개 |
| `/admin/settings` | 플래그 (§14), 서비스 계정·카카오 키 **설정 여부만** 표시 (값 없음) |

## 14. 출시 · 기능 플래그

| 설정 키 (`SystemConfigService`) | 기본 | 뜻 |
|---|---|---|
| `accountFeaturesEnabled` | 0 | 1이면 앱이 저장·좋아요·관심 버튼과 프로필 로그인 구역을 보임 |
| `authKakaoEnabled` | 1 | 카카오만 끄기 (장애 때). 서비스 계정·키 없으면 1이어도 꺼짐 |
| `authAppleOnAndroidEnabled` | 0 | v1 그대로 |
| `followedStoryAlertEnabled` | 0 > 확인 후 1 | 관심 사안 후속 알림 전체 스위치 (계정별 기본 켬, D9) |

순서: ① 서버 배포(새 API 추가만, 플래그 0) > 운영에서 3공급자 로그인·삭제 확인 ② 앱 스토어 빌드 (**앱 배포는 사장님 "배포해줘" 때만**) ③ 방침·삭제 페이지·스토어 선언 갱신(#242) 후 `accountFeaturesEnabled=1` ④ 1주 지표 확인 후 `followedStoryAlertEnabled=1`.

## 15. 진행 중 v1 작업에 주는 영향 (최소 변경)

v1 구현 세션은 **지금 하던 대로 계속**하고 아래만 반영한다.

| v1 작업 | 처리 |
|---|---|
| 서버 `FirebaseIdTokenVerifier`, `firebase.project-id`, `FirebaseTestTokens` | **그대로.** `sign_in_provider=custom` + `provider` claim `KAKAO` + uid `kakao:` 접두를 `KAKAO` 로 받는 분기만 추가 |
| `AccountProvider` | `KAKAO` 추가 |
| `V0.19.0__add_retention_accounts_likes.sql` (미병합) | 같은 파일 안에서: `article_like` 계정만(설치 id 해시 열·인덱스·check 삭제), `account.is_device_state_merge_answered` 추가 |
| 좋아요 `installationId` 주인, `likes/state` | 삭제, 좋아요 인증 필수. `InstallationIdHasher` 공통화는 의견 보내기용으로 유지 |
| `POST /auth/sign-in` `deviceState` | 선택 칸으로, 합치기는 `/me/device-state-merge` 로 분리 (정책 `DeviceStateMergePolicy` 그대로) |
| `AccountDeletionService` | 후처리에 카카오 연결 끊기 + Firebase Admin `deleteUser` 추가 |
| 앱 `firebase-auth-client.ts`, RNFirebase·`expo-build-properties`·apple·google 클라이언트 | **그대로.** `signInWithCustomToken` 함수 하나 추가 |
| 앱 `saved-article-storage.ts`(기기 저장), `login-prompt-policy.ts`(5건째 안내) | 삭제 (D3). 저장·좋아요·관심은 로그인 상태에서만 서버로 |
| 앱 계정 삭제 흐름 | Google·카카오는 다시 로그인 없이 `DELETE /me` > signOut. Apple(iOS)만 v1 대로 다시 로그인 + revokeToken. `currentUser.delete()` 호출 삭제 (서버가 지움) |
| 앱 더보기 계정 카드·계정 묶음·`saved-articles` 화면 | 프로필 탭(#241)으로 옮김. 설정 계정 묶음은 로그아웃·계정 삭제만 |
| `SbSignInButton` | 카카오(바탕 #FEE500, 글자 검정 85%, 카카오 가이드 로고) 추가 + 최근 로그인 배지. 카카오 색은 디자인 토큰 `brandKakao*` 로 |
| 새로 추가 (서버) | `KakaoIdTokenVerifier`, `FirebaseCustomTokenIssuer`(firebase-admin), `AuthKakaoController`, 설정 `secbrief.auth.firebase.service-account-json`·`secbrief.auth.kakao.native-app-key`·`admin-key` |
| 새로 추가 (앱) | `kakao-sign-in-client.ts`, `npx expo install @react-native-kakao/core @react-native-kakao/user`, `app.config.js` plugin `nativeAppKey` (env `EXPO_PUBLIC_KAKAO_NATIVE_APP_KEY`) |
| 나머지 (코호트, 저장 서버 API, 읽음 동기화, 관리자, 장기 미사용, 콘솔 설정 완료분) | 그대로 |

## 16. 하위 이슈 (구현 추적)

| # | 하위 이슈 | 들어가는 것 | 의존 |
|---|---|---|---|
| P1 #238 | 서버 로그인 확장: v1 Firebase 검증 + 카카오 커스텀 토큰, 서비스 계정, 계정 삭제 후처리 | §5, §9.1 account, §10 auth, §12 | 서비스 계정 키·카카오 키 (§17) |
| P2 #239 | 앱 로그인 시트(카카오 추가)·최근 로그인·게이트·옮기기 시트 | §5.4·5.5·6·8 | P1 계약 |
| P3 #240 | 저장·좋아요·관심 있어요 (로그인 필수, 사안 따라가기, 후속 알림) | §3, §9.1, §10 | P1 |
| P4 #241 | 더보기 > 프로필 탭, ⚙ 설정 마운트, 계정 삭제 화면 | §7, §12 화면 | 설정 재사용 라우트 작업 |
| P5 #242 | 방침·삭제 페이지·스토어 선언 | 아래 표 | P1~P3 확정 |
| P6 #243 | CVE 대응 기록 — **2단계** (D8) | §11 | 다음 단계 |
| 나중 | 저장한 글 알림, 공급자 연결, 연속 방문, 아침 요약 개인화 | - | - |

### 스토어 · 방침 · 콘솔

| 어디 | 할 일 |
|---|---|
| `site/privacy.html` | v1 §10 항목 + 카카오(주식회사 카카오, 카카오 로그인: 회원번호를 Firebase 사용자 id 로 보관·연결 끊기에 사용), 관심 있어요·좋아요·최근 본 소식. "로그인 없이 모든 소식을 볼 수 있고, 저장·좋아요·관심 있어요는 로그인해야 써요" |
| Play 데이터 보안 | 사용자 ID(앱 기능, 선택), 앱 활동 > 앱 내 상호작용(저장·좋아요·관심·읽음), 전송 암호화, 삭제 요청 가능, 삭제 웹 주소 `delete-data.html` |
| App Store 개인정보 라벨 | 식별자 > 사용자 ID(앱 기능, 연결됨), 사용 데이터 > 제품 상호작용(앱 기능·분석, 연결됨), 추적 없음 |
| 카카오 디벨로퍼스 | 앱 만들기, 플랫폼 Android(패키지 + 키 해시 3개) · iOS(번들 ID), 카카오 로그인 ON, OpenID Connect ON, 동의항목 없음 |
| Google Cloud `secbrief-515308` | 서비스 계정 `secbrief-auth-server` + 키(JSON) |
| Apple | **추가 작업 없음** (v1 A2·A3·F5b 완료, Return URL 은 Firebase handler 그대로) |

## 17. 사장님 입력값 (남은 것)

| # | 무엇 | 어디에 넣나 |
|---|---|---|
| 1 | 카카오 **네이티브 앱 키** | mobile `ENV_FILE` 비밀값 `EXPO_PUBLIC_KAKAO_NATIVE_APP_KEY` + 서버 `secbrief.auth.kakao.native-app-key` |
| 2 | 카카오 **어드민 키** (계정 삭제 연결 끊기) | 서버 `application-prod.yml` `secbrief.auth.kakao.admin-key` |
| 3 | 카카오 **REST API 키** | **지금은 필요 없음** (네이티브 SDK 만 씀, 웹 흐름 대안일 때만) |
| 4 | Android **키 해시**: Play 앱 서명 키 SHA-1, 업로드 키 SHA-1 (+ 로컬 디버그 키) > base64 로 카카오 콘솔 등록 | 카카오 콘솔 |
| 5 | 카카오 **OpenID Connect ON** | 카카오 콘솔 |
| 6 | Firebase **서비스 계정 키(JSON)** `secbrief-auth-server`, 역할 Firebase Authentication Admin | 서버 `application-prod.yml` `secbrief.auth.firebase.service-account-json` (base64) |
| 7 | Apple Services ID Return URL | **필요 없음** (B 는 Firebase handler 그대로, 이미 완료) |

## 18. 테스트 계획

| 층 | 테스트 |
|---|---|
| 서버 단위 | `KakaoIdTokenVerifier`: 테스트 RSA 키 — 정상, iss·aud·exp·alg·kid·nonce 틀림, 모르는 kid 1번 다시 받기. `FirebaseCustomTokenIssuer`: 테스트 서비스 계정 키로 만든 토큰의 uid·claims·서명. Firebase ID 토큰 검증: custom + KAKAO claim 받음, custom + 다른 claim 거부. `DeviceStateMergePolicy`(v1, 동의·거절). 관심 새 소식(사안 있음·없음·CVE), 하루 1번 알림. 삭제 후처리 실패 재시도 |
| 서버 통합 | Flyway(Testcontainers), 카카오 토큰 > 커스텀 토큰(외부 호출은 가짜), sign-in > me > 좋아요(인증 없으면 401) > 삭제 후 표 비움, 계약 JSON, 관리자 화면 렌더 |
| 앱 단위 (jest) | 로그인 시트 순서·플래그·최근 로그인 배지, 게이트(로그아웃 누름 > 시트 > 로그인 > 이어 하기 1번, 취소 시 없음), 옮기기 시트 값 있는 줄만, 좋아요 0 숨김, 삭제 순서(Apple 만 다시 로그인), 매퍼 계약 |
| 아키텍처 규칙 | 카카오 SDK import 는 `kakao-sign-in-client.ts` 만, 카카오 색은 토큰만 |
| 실기기 | iOS·Android 각 3공급자 (카카오톡 설치·미설치), 로그아웃·재로그인 배지, 두 기기 합치기, 삭제 후 카카오 "연결된 서비스" 에서 사라짐·Firebase 콘솔 사용자 사라짐, 라이트·다크 |
| 검증 명령 | 서버 `./gradlew compileJava` + 테스트, 앱 `npx tsc --noEmit`, `npx expo lint`, `npx jest`, `npx expo prebuild` iOS·Android |

## 19. 확인한 근거 (2026-12-01)

| 항목 | 내용 | 근거 |
|---|---|---|
| 카카오 ID 토큰 | `iss` 고정, `aud` = SDK 초기화 앱 키, RS256, nonce 지원. JWKS 주소는 문서에서 확인 못 함 | developers.kakao.com/docs/ko/kakaologin/rest-api, /utilize |
| 카카오 OIDC·동의항목 | 카카오 로그인 ON > OpenID Connect ON, "동의항목을 설정하지 않아도 됩니다" | /kakaologin/prerequisite |
| 카카오 연결 끊기 | `POST https://kapi.kakao.com/v1/user/unlink`, `KakaoAK ${어드민 키}`, `target_id_type=user_id` | /kakaologin/rest-api |
| 카카오 키 해시 | Android 네이티브 앱 키 플랫폼에 필수 | /app-setting/app |
| `@react-native-kakao/*` 3.2.0 | MIT, peer expo >=52·RN >=0.76, TurboModule, plugin `nativeAppKey`, `login({nonce})` > `idToken` | npm 패키지 코드 |
| firebase-admin (Java) | 9.9.0 | Maven Central |
| 그 밖 (4.8, 5.1.1(v), Firebase ID 토큰, RNFirebase, Apple·Google) | v1 §12 그대로 | v1 |

## 20. 위험

| 위험 | 대응 |
|---|---|
| 서비스 계정 키 유출 | 운영 설정 비밀값 한 곳, 역할 최소(Firebase Authentication Admin), 로그·관리자에 값 없음, 유출 시 키 폐기·재발급 절차를 #238 에 |
| 카카오 aud 를 REST 키로 잘못 잡음 | 설정 값으로 두고 실기기 첫 로그인 로그로 확인 |
| 카카오 키 해시 누락 (Play 앱 서명 키) | 앱 서명·업로드·디버그 3개를 #238·#239 체크 항목으로 |
| RNFirebase `useFrameworks: dynamic` 와 카카오 SDK 함께 iOS 빌드 | v1 M1 확인 때 카카오 패키지도 함께 넣어 한 번에 확인 |
| 로그인 필수라 반응 수가 적음 | 동작별 게이트 전환율을 보고 문구 조정 |
| v1 작업과 충돌 | §15 표만 반영, 나머지는 v1 세션이 하던 대로 |
