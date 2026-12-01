# 리텐션: SNS 로그인 · 좋아요 · 관심 있어요 · 저장 설계 초안 (#127)

상태: **초안 (사용자 결정 전)**. 구현은 승인 뒤 단계별 이슈로 나눈다.
기준: `develop` 575d16a (v0.14.5), 2026-12-01.

## 0. 지금 상태 (코드에서 확인한 것)

| 영역 | 지금 | 위치 |
|---|---|---|
| 사용자 식별 | 계정 없음. 서버가 아는 기기는 **알림을 켠 기기의 푸시 토큰**뿐 (`push_device`, 알림을 모두 끄면 행 삭제) | V0.5.0, #119 |
| 관심 기술 | 기기 저장(`secbrief.alertInterests`) + 기기 등록 때 서버 `push_device` 관심 행에 복사. 단건 켜고 끄기 `PUT /api/v1/push-devices/interest` (#128 `SbSubscribePill`) | #93, #128 |
| 읽음 기록 | 기기에만 (`secbrief.readArticleIds` 최근 500건, `secbrief.notificationReadState`) | 앱 |
| 설치 id | 기기 임의 UUID(`secbrief.installationId`). 서버는 의견 보내기에서만 SHA-256 해시로 저장 | #149 |
| 이용 집계 | `api_usage_daily(usage_date, usage_group, request_count)`: 경로 묶음별 **요청 건수만** (IP·UA·기기 값 읽지 않음) | `ApiUsageCountFilter` |
| 알림 지표 | 알림 기록별 대상·받음·실패·무효 기기 수, `open_count`(누름 횟수), 피드백 HELPFUL·NOT_RELEVANT | #129, #148, #165 |
| 공유 지표 | 공유 페이지 방문·인앱 브라우저·앱에서 열기·스토어 누름 일별 건수 | #126, #129 |
| 반응·저장 | **없음** | - |
| 서버 인증 | Spring Security 는 관리자 폼 로그인 전용. 공개 API 는 인증 없음 | `SecurityConfig` |
| 개인정보처리방침 | `site/privacy.html`: "회원가입과 로그인을 요구하지 않습니다", "기기 식별값은 푸시 토큰 말고는 수집하지 않습니다" | `site/` |

> 확인 필요: develop 의 `site/privacy.html` 에는 #149 의 설치 id 해시·회신용 이메일(선택) 문구가 보이지 않는다. 이 설계와 별개로 지금 방침이 실제 수집과 맞는지 먼저 확인한다.

## 1. 목표와 측정 지표

목표: **다시 열 이유를 만든다** (나중에 읽을 글이 쌓여 있음, 내 기술 소식이 옴, 기기를 바꿔도 이어짐).
기능을 늘리기 전에 **지금 재방문을 잴 수 있게** 만드는 것이 먼저다. 지금은 D1·D7 을 잴 방법이 없다.

| 지표 | 정의 | 지금 잴 수 있나 |
|---|---|---|
| 화면 요청 수 | 일별 오늘·소식 목록·상세·검색 요청 건수 | **있음** (`api_usage_daily`, 순 사용자 아님) |
| 알림 누름률 | 알림 기록별 누름 ÷ 받은 기기 | **있음** (`open_count` ÷ `accepted_device_count`, 누름은 같은 기기 중복 포함) |
| 알림 켠 기기 수 | `push_device` 행 수, 관심 기술 켠 기기 수 | **있음** (스냅숏, 일별 추이는 없음) |
| 알림 만족 | HELPFUL ÷ (HELPFUL + NOT_RELEVANT) | **있음** (#165) |
| 공유 > 앱 유도 | 공유 페이지 사람 방문 > 앱에서 열기·스토어 누름 | **있음** (#129) |
| D1 / D7 / D30 재방문 | 설치(첫 실행) 날 코호트 중 N일 뒤 앱을 연 비율 | **없음** > 1단계에서 추가 |
| 일 활성 기기(DAU) | 그날 앱을 연 기기 수 | **없음** > 1단계 코호트 집계의 합으로 얻음 |
| 저장 수 / 저장 후 읽음률 | 일별 저장 건수, 저장한 글을 다시 연 비율 | **없음** (기능 없음) > 1단계 |
| 구독 알약 노출·누름 | #128 알약이 보인 수·누른 수 | **없음** (#128 후속으로 남김) > 1단계 |
| 좋아요 수 | 기사별·일별 | **없음** > 2단계 |
| 로그인 전환율 | 로그인 안내 노출 > 로그인 완료 | **없음** > 3단계 |

### 1.1 식별값 없이 D1·D7 재는 방법 (추천)

- 앱이 **처음 실행한 날(서울 날짜)** 을 기기에 저장한다 (`secbrief.firstOpenedOn`, 이미 설치된 앱은 업데이트 뒤 첫 실행일 = 코호트 시작으로 둠).
- 서울 날짜마다 첫 앞으로 오기(foreground)에서 1번 `POST /api/v1/app-opens {firstOpenedOn, platform}` 를 보낸다.
- 서버는 `app_open_daily(open_date, first_opened_on, platform, open_count)` 를 +1 만 한다. **설치 id·토큰·IP 를 받지도 저장하지도 않는다** (`ApiUsageCountFilter` 와 같은 원칙).
- D1 = `open_date = 코호트일+1` 건수 ÷ `open_date = 코호트일` 건수. DAU = 그날 행 합.
- 한계: 앱 삭제 후 재설치·저장소 초기화는 새 코호트가 된다. 기기가 같은 날 2번 보내는 버그는 막을 수 없다 (기기 쪽 "오늘 보냄" 표시로 막음). 소수 표본이라 주 단위로 본다.
- 대안: 설치 id 해시로 `app_installation_active_day` 를 남기면 정확하지만 **새 기기 식별값 저장**이라 방침·스토어 선언이 바뀐다. 1단계에는 쓰지 않는다.

## 2. 로그인 선택지

### 2.1 방식 비교

| 안 | 내용 | 장점 | 단점 |
|---|---|---|---|
| A. 계정 없음 유지 | 반응·저장은 기기에만 (또는 설치 id 해시) | 개인정보·심사 변화 최소, 바로 시작 | 기기를 바꾸면 사라짐 |
| **B. 익명 기본 + 선택 로그인 (추천, 3단계)** | 지금처럼 쓰고, 원하는 사람만 로그인해 동기화 | 진입 장벽 없음, 서비스 원칙(최소 수집) 유지 | 합치기 규칙·계정 삭제·심사 부담 |
| C. 로그인 필수 | 첫 화면에서 로그인 | 사용자 수·식별 명확 | 이탈 큼. 보안 소식 읽기에 계정이 필요할 이유가 없음. Apple 5.1.1 (계정 없이 쓸 수 있는 기능에 로그인 강요 금지) 위험. **비추천** |

### 2.2 공급자 순서

| 순서 | 공급자 | 이유 | 앱 쪽 (구현 때 Expo SDK 58 문서로 확인) |
|---|---|---|---|
| 1 | **Apple** | iOS 에서 다른 SNS 로그인을 넣으면 같은 수준의 개인정보 보호 로그인을 함께 줘야 함 (App Store 심사 지침 4.8). Sign in with Apple 이 이 조건을 채움 | `expo-apple-authentication` (Expo 공식) |
| 1 | **Google** | Android 사용자 기본 계정 | `@react-native-google-signin/google-signin` 또는 `expo-auth-session` (택1, 확인 필요) |
| 2 | 카카오 | 국내 사용자 친숙. 대신 네이티브 SDK·카카오 개발자 앱 등록·심사 문구 추가 | 커뮤니티 config plugin (EAS 빌드 필요, 확인 필요) |

- Apple 을 빼고 카카오·Google 만 넣으면 iOS 심사에서 거절될 수 있다. **iOS 에는 Apple 을 늘 함께** 둔다.
- 4.8 문구는 2024년에 "Sign in with Apple 필수"에서 "같은 조건의 로그인 제공"으로 바뀌었다고 알고 있으나, **구현 시점의 지침 원문을 다시 확인**한다.

### 2.3 개인정보 최소화

- **받는 것**: 공급자 이름 + 공급자 사용자 번호(sub)뿐. 이름·이메일·프로필 사진·전화번호·생일은 요청 범위(scope)에 넣지 않고, 받더라도 저장하지 않는다.
  - Apple: `requestedScopes` 비움. Google: `openid` 만 (id token 에 이메일이 와도 버림). 카카오: 회원번호만 (닉네임·이메일 동의 항목 끔).
- **저장 형태**: sub 원문 대신 `HMAC-SHA256(공급자:sub, 서버 비밀)` 만 저장해 같은 사람 찾기에만 쓴다. 비밀은 설정 저장소 비밀값(AES-256-GCM, 기존 방식)으로 둔다.
- **공급자 토큰 저장 안 함**: Apple 계정 삭제 때 필요한 토큰 철회는 삭제 화면에서 Apple 로그인을 한 번 더 받아 그 인가 코드로 처리한다 (refresh token 을 보관하지 않음).
- 서버 세션: 자체 발급 access token(짧게, 예 1시간) + refresh token(회전, 예 90일, 서버는 해시만). 기기는 `expo-secure-store` 에 보관 (새 패키지).
- 공개 API 는 지금처럼 인증 없이 열려 있고, 로그인은 `/api/v1/me/**` 에만 필요하다.

### 2.4 기기 데이터 > 계정 합치기

로그인 요청에 기기 상태를 함께 보내고, 서버가 한 트랜잭션에서 합친 결과를 돌려준다. 앱은 돌려받은 값으로 기기 값을 맞춘다.

| 데이터 | 처음 로그인 (빈 계정) | 이미 쓰던 계정 (두 번째 기기) | 단일 원본 (로그인 뒤) |
|---|---|---|---|
| 관심 기술 (제품·분야·생태계) | 기기 값 그대로 | **합집합** | 계정 |
| 받는 방식(즉시·아침 요약, 시각) | 기기 값 | 계정 값 유지 (기기 값 버림) | 계정 |
| 저장한 소식 | 기기 값 | 합집합, 저장 시각은 이른 것 | 계정 |
| 읽은 소식 | 기기 값 (최근 500) | 합집합 후 최근 500 | 계정 |
| 좋아요 (2단계 설치 id 해시 행) | 그 설치의 행을 계정으로 옮김 | 같은 기사 중복은 1개로 | 계정 |
| 알림 종류·방해 금지 시간·논문 묶음 | **기기에 둠** (기기마다 시간대·쓰임이 다름) | 기기에 둠 | 기기 (`push_device`) |
| 알림함 읽음 기록 | 기기에 둠 (기기 전용 기록이 섞여 있음) | 기기에 둠 | 기기 |

- `push_device.account_id`(선택)를 두어 로그인한 기기를 계정에 잇는다. 알림 판정(`AlertRoutingPolicy`)은 계정이 연결된 기기면 **계정 관심 기술**을, 아니면 기기 관심 기술을 읽는다 (사본을 두 곳에 두지 않음).
- 알림을 모두 꺼서 `push_device` 행이 지워져도 계정 값은 남는다.
- 로그아웃: 기기에 마지막 사본을 남기고 연결만 끊는다 (알림이 갑자기 끊기지 않게). 추천안, 결정 질문 9.
- 계정 삭제: 계정·연결·저장·읽음·좋아요(계정 행)·세션 즉시 삭제, `push_device.account_id` 는 비움. Apple 토큰 철회 실패는 재시도 표에 남겨 다시 한다.

## 3. 반응 기능 정의 (겹치지 않게)

| 반응 | 한 문장 정의 | 누가 보나 | 무엇에 쓰나 | 대상 | 익명 | 로그인 |
|---|---|---|---|---|---|---|
| **저장** | "나중에 다시 읽을 글" 개인 목록 | 나만 | 저장한 소식 목록, (나중) 안 읽은 저장 글 알림 | 기사 | **기기에 저장** (1단계) | 계정 동기화 (3단계) |
| **관심 있어요** | "이 제품·분야 소식을 더 받을래요" = **관심 기술 추가** | 나만 | 내 기술 칩, 관심 알림, 아침 요약 | 기사가 아니라 **태그(제품·분야·생태계)** | 지금 #128 그대로 됨 | 계정 동기화 |
| **좋아요** | "이 브리핑이 도움됐어요" 공개 반응 | 운영자 (사용자 공개는 결정 질문 3) | 인기 정렬 신호, AI 브리핑 품질 신호(#164 와 같이 봄) | 기사 | 설치 id 해시 1행 (2단계) | 계정 행 |

- **관심 있어요는 새 버튼을 만들지 않는다.** 기사 상세 영향 대상 옆 `SbSubscribePill`(#128)이 이미 같은 일을 한다. 글자를 "알림 받기"로 둘지 "관심 있어요"로 바꿀지만 정한다 (결정 질문 4). 관심 기술이 곧 알림 조건이라 두 단어가 다른 상태를 가리키면 안 된다.
- 저장과 좋아요의 차이: 저장은 **나를 위한 목록**(다시 열 이유), 좋아요는 **글에 대한 평가**(모두를 위한 신호). 한 버튼이 두 뜻을 갖지 않게 아이콘도 다르게 (북마크 / 엄지).
- 알림 피드백(#165 "도움됐어요·관련 없어요")은 **알림 1건**에 대한 평가로 그대로 둔다. 좋아요는 기사 단위.

## 4. 데이터 모델 초안

### 1단계

```sql
-- 앱 연 기기 수 코호트 집계 (식별값 없음: 기기가 서울 날짜마다 1번 보냄)
create table app_open_daily (
    open_date        date        not null,  -- 서울 날짜
    first_opened_on  date        not null,  -- 기기가 처음 실행한 서울 날짜 (코호트)
    platform         varchar(16) not null,  -- ANDROID, IOS, WEB
    open_count       bigint      not null default 0,
    primary key (open_date, first_opened_on, platform)
);
```
- 저장은 기기만: `secbrief.savedArticles` `[{articleId, savedAt}]` (최대 300건, 넘으면 저장할 때 오래된 것부터 빼고 토스트로 알림).
- 저장·구독 알약 지표는 기존 `api_usage_daily` 에 묶음 추가: `ARTICLE_SAVE`, `ARTICLE_UNSAVE`, `SUBSCRIBE_PILL_SHOWN`, `SUBSCRIBE_PILL_TAPPED` (건수만, `POST /api/v1/usage-events`).

### 2단계

```sql
-- 기사 반응 (지금은 LIKE 만): 주인은 설치 id 해시 또는 계정 중 하나
create table article_reaction (
    id                    bigint generated by default as identity primary key,
    article_id            bigint      not null references article (id) on delete cascade,
    reaction_kind         varchar(16) not null,   -- ArticleReactionKind: LIKE
    installation_id_hash  varchar(64),            -- 익명 (SHA-256, #149 와 같은 해시)
    account_id            bigint,                 -- 3단계에서 FK 추가
    created_at            timestamptz not null default now(),
    check ((installation_id_hash is null) <> (account_id is null))
);
create unique index ux_article_reaction_installation on article_reaction (article_id, reaction_kind, installation_id_hash) where installation_id_hash is not null;
create unique index ux_article_reaction_account on article_reaction (article_id, reaction_kind, account_id) where account_id is not null;
```

### 3단계 (로그인)

| 표 | 열 (요약) | 비고 |
|---|---|---|
| `account` | id, created_at, last_seen_at | 이름·이메일 없음 |
| `account_identity` | account_id, provider(APPLE·GOOGLE·KAKAO), subject_hash, linked_at | unique(provider, subject_hash). 한 계정에 공급자 여러 개 연결 가능 |
| `account_session` | id, account_id, refresh_token_hash, platform, created_at, expires_at, last_used_at | 회전 때 이전 행 폐기 |
| `account_interest` | account_id, kind, code | 계정 관심 기술 (단일 원본) |
| `account_alert_digest` | account_id, delivery_mode, digest_time | 받는 방식 |
| `account_saved_article` | account_id, article_id, saved_at | 기사 삭제 시 cascade |
| `account_read_article` | account_id, article_id, read_at | 최근 500건만 유지 |
| `account_deletion_retry` | id, provider, payload_hash, attempt_count, next_attempt_at | Apple 토큰 철회 재시도 (개인 값 없음) |
| `push_device.account_id` | nullable FK, on delete set null | |

모듈: 엔티티·저장소는 `SB-Domain-Member` `member.account`, 합치기·로그인 유스케이스는 `SB-Application` `application.account`, 공급자 토큰 검증은 공급자마다 `SocialIdentityVerifier` 구현 1개 (Apple·Google JWKS, 카카오 OIDC), 진입점·보안 필터는 `SB-Web`.

## 5. API 초안

| 단계 | API | 요청 > 응답 |
|---|---|---|
| 1 | `POST /api/v1/app-opens` | `{firstOpenedOn, platform}` > 204 (미래 날짜·모르는 플랫폼은 400 없이 무시하고 204) |
| 1 | `GET /api/v1/articles/by-ids?ids=1,2,3` | 저장한 소식 목록용 기사 카드 묶음 (최대 50, 없는 id 는 빠짐, 기존 목록 응답과 같은 카드 모양) |
| 1 | `POST /api/v1/usage-events?type=ARTICLE_SAVE\|...` | 건수 +1 > 204 (공유 이벤트와 같은 방식) |
| 2 | `PUT /api/v1/articles/{id}/reactions/LIKE` / `DELETE` | `{installationId}` > `{isLiked}`. 속도 제한(설치당 1분 30번, 전체 1시간 상한) `REACTION_RATE_LIMITED` |
| 2 | `POST /api/v1/articles/reactions/state` | `{installationId, articleIds[≤50]}` > `{likedArticleIds[]}` |
| 3 | `POST /api/v1/auth/{provider}/sign-in` | `{idToken 또는 authorizationCode, nonce, installationId, deviceState{interests, digest, savedArticles, readArticleIds, pushToken}}` > `{accessToken, refreshToken, accessTokenExpiresInSeconds, account{id, providers[]}, mergedState}` |
| 3 | `POST /api/v1/auth/refresh` · `POST /api/v1/auth/sign-out` | refresh 회전 / 이 기기 세션 폐기 + 기기 연결 끊기 |
| 3 | `GET /api/v1/me/state` | `{interests, digest, savedArticles, readArticleIds}` (앱 시작·앞으로 올 때) |
| 3 | `PUT·DELETE /api/v1/me/saved-articles/{articleId}`, `GET /api/v1/me/saved-articles?cursor=` | 저장 |
| 3 | `PUT /api/v1/me/interests` (+ 단건 켜고 끄기) | 로그인 기기는 #128 API 대신 이쪽 |
| 3 | `POST /api/v1/me/identities/{provider}` · `DELETE` | 공급자 연결 추가·해제 (마지막 1개는 해제 불가) |
| 3 | `DELETE /api/v1/me` | `{appleAuthorizationCode?}` > 계정 전체 삭제 + Apple 철회 |

- 응답 모양은 기존 규칙대로 `ApiResponse.of`, 오류는 `CustomException(ErrorCode)` (새 코드: `AUTH_TOKEN_INVALID`, `AUTH_PROVIDER_NOT_SUPPORTED`, `AUTH_SESSION_EXPIRED`, `ACCOUNT_LAST_IDENTITY`, `REACTION_RATE_LIMITED`).
- 공개 API 계약 예시 파일(`contract/*.json`)과 앱 `api-shape-contract.test.ts` 에 새 응답을 더한다.
- 배포 전환 중 이전 서버가 새 요청을 받으면 404 가 날 수 있으므로 앱은 1·2단계 호출 실패를 조용히 넘긴다 (화면은 그대로).

## 6. 관리자 화면 (사이드바 "알림·사용자" 묶음)

| 단계 | 화면 | 내용 |
|---|---|---|
| 1 | `/admin/retention` | 코호트 표 (첫 실행 주·일 x D1·D7·D30, 플랫폼 거르기), 일 활성 기기 추이, 알림 누름률 추이(기존 값), 저장·저장 해제·구독 알약 노출·누름 일별 |
| 1 | 대시보드 카드 | "어제 앱 연 기기 N · D1 N%" 한 줄 |
| 2 | `/admin/reactions` | 최근 7일 좋아요 많은 기사 표(브리핑 품질 점검 #164 결과와 나란히), 일별 좋아요 수, 속도 제한 걸린 건수 |
| 3 | `/admin/accounts` | 계정 수·공급자별 수·일별 가입·삭제·로그인 실패(사유별). 개인을 찾는 검색은 **계정 번호만**. 이메일 삭제 요청 처리용 "계정 번호로 삭제"(감사 기록), Apple 철회 재시도 대기 건수 |

## 7. 앱 화면 위치 (디자인 시스템·카드 위계 #137)

| 자리 | 넣는 것 | 지키는 규칙 |
|---|---|---|
| 기사 상세 아래 고정 줄 (`SbBottomActionBar`) | **저장**(북마크, 켜짐 채움) 추가. 2단계에 좋아요(엄지) | 지금 줄(원문 보기 + 링크 복사 + 공유)에 아이콘이 늘어 붐비지 않게: 원문 보기(주 버튼) + 저장 + 공유로 두고 링크 복사는 공유 시트 안 "원문 링크 복사"로 옮기는 안 (결정 질문 5) |
| 기사 상세 영향 대상 | 관심 있어요 = 기존 `SbSubscribePill` | 새 부품 없음 |
| 목록 카드 (`SbArticleRow`·`SbHeadlineCard`) | 저장한 글이면 아래 작은 줄(`SbArticleFootnote`)에 작은 북마크 표시 | **머리 줄을 늘리지 않음**, 좋아요 수 배지 없음 (#137 배지 정책) |
| 목록 행 길게 누르기 | 저장 / 저장 해제 (2단계, 햅틱 + 토스트) | `SbPressable`, `showSbToast` |
| 더보기 탭 맨 위 | "저장한 소식 N" 행 > 새 화면 `saved` (최신 저장순, 읽은 글 흐리게, 빈 상태 그림) | `SbEmptyState`(새 그림은 `pro-image`, 같은 세트), `SbListRow` |
| 저장 토스트 | "저장했어요 · 저장한 소식 보기" | 해요체·긍정형 |
| 더보기 탭 "계정" 묶음 (3단계) | 로그인 전: "기기를 바꿔도 이어 봐요" 짧은 카드 + 로그인 버튼. 로그인 뒤: 연결된 서비스, 로그아웃, 계정 삭제 | 공급자 버튼은 각 사 가이드 모양(Apple 버튼 규격). 설명 줄 과하게 붙이지 않음 |
| 로그인 시트 | Apple · Google (· 카카오) 버튼 3줄, 하단 개인정보처리방침 링크 | `SbBottomSheet` |
| 로그인 안내 시점 | 저장 5건째·관심 기술 저장 직후 **1번만** "기기를 바꿔도 저장한 소식이 남아요" | 반복 노출 금지 (기기에 닫은 기록) |
| 계정 삭제 | 2단계 확인 (`SbDialog`) > 결과 화면 | 에러 코드 함께 |

## 8. 단계 나누기

| 단계 | 범위 | 새 개인정보 | 대략 규모 |
|---|---|---|---|
| **1단계 (추천 최소 범위)** | ① 코호트 재방문 집계(`app_open_daily`) + `/admin/retention` ② 기사 **저장**(기기만) + 저장한 소식 화면 + `articles/by-ids` ③ 저장·구독 알약 건수 집계 ④ 관심 있어요 = #128 알약 문구 결정만 | **없음** (건수만) | 서버 1~2일, 앱 2~3일 |
| 2단계 | 좋아요(설치 id 해시) + `/admin/reactions`, 목록 길게 눌러 저장, 저장한 글 알림(안 읽은 저장 글 3일 뒤 1번, 기본 꺼짐) | 설치 id 해시 (방침·스토어 선언 갱신) | 서버 2일, 앱 2일 |
| 3단계 | Apple + Google 로그인, 합치기, 동기화(관심 기술·받는 방식·저장·읽음), 계정 삭제, `/admin/accounts`, 방침·스토어 선언·삭제 페이지 갱신 | 공급자 사용자 번호(해시), 세션 | 서버 5~7일, 앱 4~5일, 심사 1~2회 |
| 4단계 | 카카오 로그인, 아침 요약 개인화(저장·좋아요 반영), 연속 방문 표시 | 카카오 회원번호(해시) | 1단계 지표를 본 뒤 결정 |

1단계를 먼저 두는 이유: 지금 재방문을 잴 수 없어 로그인의 효과도 잴 수 없다. 저장은 계정 없이도 "다시 열 이유"를 주고, 개인정보·심사 변화가 없다.

## 9. 비용·위험

| 항목 | 내용 | 대응 |
|---|---|---|
| App Store 4.8 | 다른 SNS 로그인이 있으면 같은 조건의 로그인(Sign in with Apple) 필요 | 3단계에 Apple 을 처음부터 함께 |
| App Store 5.1.1(v) | 계정을 만들 수 있으면 **앱 안에서 계정 삭제** 필수, Sign in with Apple 은 삭제 때 토큰 철회 | 계정 삭제 화면 + 재인증 철회 + 재시도 |
| Google Play 계정 삭제 정책 | 앱 안 삭제 경로 + 웹에서 삭제를 요청할 수 있는 주소 | `site/delete-data.html` 을 계정 기준으로 고침 |
| 스토어 개인정보 선언 | App Store 개인정보 라벨(식별자·사용 데이터), Play 데이터 보안 양식 | 2·3단계 배포 전에 갱신 (1단계는 변화 없음) |
| 개인정보처리방침 | 지금 "로그인 없음, 푸시 토큰 말고 식별값 없음" | 2·3단계마다 시행일 갱신. #149 반영 여부 먼저 확인 |
| 개인정보보호법 | SNS 사용자 번호도 개인정보 | 수집 항목·목적·보관 기간 고지, 장기 미사용 계정 처리 기준 (결정 질문 10) |
| 남용 | 익명 좋아요 부풀리기 | 설치당·전체 속도 제한, 좋아요는 정렬 보조 신호로만 |
| 보안 | 세션 탈취, 공급자 토큰 위조 | JWKS 서명·aud·nonce 검증, refresh 회전·해시 저장, `/api/v1/me/**` 만 인증 |
| 운영 | 공급자 키 관리 (Apple 서비스 키, Google OAuth 클라이언트, 카카오 앱 키) | 설정 저장소 비밀값, 비밀값 커밋 금지 |
| 비용 | 공급자 로그인 자체는 무료 (Apple 개발자 계정은 이미 있음). 서버 저장량 작음 | - |

## 10. 하지 않는 것

- 로그인 필수, 이메일·이름·프로필 수집, 공개 프로필·댓글·팔로우.
- 광고·외부 분석 도구(Firebase Analytics 등) 추가. 지표는 서버 건수 집계로만.
- 좋아요 수를 카드에 보이기 (결정 질문 3 에서 바꾸지 않는 한).
- 알림 종류·방해 금지 시간의 계정 동기화 (기기 설정으로 둠).

## 11. 사용자가 결정할 질문 (★ = 추천)

1. **1단계 범위**: ★ 지표(코호트) + 기기 저장 + 저장한 소식 화면 / 로그인까지 한 번에
2. **재방문 측정 방식**: ★ 식별값 없는 코호트 건수 / 설치 id 해시로 일별 기록 (정확하지만 방침 변경)
3. **좋아요 수 공개**: ★ 사용자에게 숫자 안 보임, 운영·정렬 신호로만 / 상세에 숫자 표시 / 좋아요 기능 자체를 빼고 저장만
4. **관심 있어요 글자**: ★ 기존 #128 알약 하나로 통합, 글자는 "알림 받기" 유지 / "관심 있어요"로 바꿈 (두 버튼으로 나누지는 않음)
5. **상세 아래 줄**: ★ 원문 보기 + 저장 + 공유, 링크 복사는 공유 시트로 / 4개 아이콘 유지
6. **저장한 소식 들어가는 곳**: ★ 더보기 탭 맨 위 행 / 탐색 탭 / 새 하단 탭
7. **로그인 공급자 순서**: ★ 3단계에 Apple + Google, 카카오는 4단계 / 카카오도 3단계에
8. **로그인 때 합치기**: ★ 관심 기술·저장·읽음은 합집합, 받는 방식은 기존 계정 값, 알림 종류·방해 금지는 기기 유지 / 매번 사용자에게 고르게
9. **로그아웃 때 기기 데이터**: ★ 기기에 사본 남김 (알림 유지) / 기기 값도 지움
10. **장기 미사용 계정**: ★ 2년 미접속 시 30일 전 앱 안 안내 후 삭제 / 사용자가 지울 때까지 보관
11. **읽음 기록 동기화**: ★ 최근 500건 동기화 / 동기화하지 않음
12. **저장한 글 알림 (2단계)**: ★ 기본 꺼짐, 더보기에서 켬 / 기본 켬
13. **시안**: ★ 1단계 화면(상세 아래 줄·저장한 소식·관리자 코호트 표)을 `pro-ui-design` 으로 2~3안 비교 후 확정 / 바로 구현
