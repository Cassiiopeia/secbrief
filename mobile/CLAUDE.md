# mobile — 시큐브리프 앱 (React Native · Expo)

Expo SDK 58, TypeScript, Expo Router. 루트 [CLAUDE.md](../CLAUDE.md)의 공통 규칙을 함께 따른다.
Expo 는 SDK 마다 API 가 바뀐다. Expo·React Native API 를 쓰기 전에 `package.json` 의 버전을 보고
`https://docs.expo.dev/versions/v58.0.0/` 문서를 확인한다. 기억으로 쓰지 않는다.

## 구조

```
mobile/
├── app.json            앱 이름·패키지 ID·아이콘·시작 화면 (네이티브 폴더는 생성물, 손대지 않음)
├── plugins/home-widget/  홈 화면 위젯 Expo plugin (#325): prebuild 때 네이티브 소스·리소스·Xcode 대상을 생성
├── native-widgets/     위젯 네이티브 원본: android/(Kotlin·res), ios/(SwiftUI·Info.plist). 앱 네이티브 폴더에는 복사본만
├── assets/             글꼴(SecBriefSans·Mono = Pretendard·D2Coding 서브셋, 원본·생성은 brand/fonts), 아이콘
├── src/
│   ├── app/            라우트만 (Expo Router, 파일 = 화면). 얇게 유지
│   ├── features/       화면 조립 · 뷰 상태 변환 · 조회 훅 (기능별 폴더)
│   ├── design/         디자인 시스템: tokens, theme, components. 진입점은 index.ts
│   ├── data/           models(형태), sources(서버·예시 데이터)
│   └── core/           config, error, format (아무 계층도 모름)
└── tests/architecture/ 규칙 테스트
```

## 화면 구성

하단 탭 6개 + 탭 밖 스택 화면 14개. 기사를 누르면 브라우저가 아니라 앱 안 상세를 연다 (원문은 상세의 원문 보기 버튼).

| 라우트 | 화면 | 역할 |
|---|---|---|
| `(tabs)/index` | 홈 | 오늘의 브리핑: 사이버위기 경보 띠(지금 단계 · 시작일, 누르면 경보단계 화면), 주요 소식, 긴급, 숫자, 주제·키워드 바로가기, 최신 |
| `(tabs)/news` | 소식 | 뉴스·공지 피드, 카테고리·주제 칩 |
| `(tabs)/vulnerability` | 취약점 | 주요만 / 악용 중 / 전체, 출처 묶음 칩(내 기술·+N), 생태계·분야 칩, 오픈소스는 주요 카드 + 그 밖 한 줄 행 (#93). `?group=&segment=&fieldCode=&ecosystemCode=&today=1` 로 열 수 있음 |
| `(tabs)/explore` | 탐색 | 검색 들머리, 키워드 순위, 주제 동향, 행사 소식 |
| `(tabs)/papers` | 논문 | 보안 논문 (#193): 주간 연구 흐름(많은 분야 3개 막대 + 단락, 자세히 보기) > 분야 칩(서버 분야) > 새 논문 묶음 알림 알약 > 최신 논문 무한 목록(cursor) |
| `(tabs)/profile` | 프로필 | 머리 톱니 > 설정. 로그아웃: 로그인 안내 카드(얻는 것 3줄 + 로그인 버튼). 로그인: 계정 머리(공급자 로고·함께한 시기, 이름 없음) > 숫자 3칸 > 저장·좋아요·관심 사안 세그먼트(관심 사안 위에 새 소식 알림 스위치). 아래 최근 본 소식 가로 5개(기기 읽음 기록, 로그아웃에서도). 계정 기능이 닫혀 있으면 최근 본 소식만 (#241) |
| `profile/recent` | 최근 본 소식 | 최근 순 카드 + 더 보기 |
| `settings` | 설정 | `SettingsSections`: 알림 설정(새 논문 묶음 포함) > 문의 > 앱 정보(버전·빌드, 개인정보처리방침, 이용약관, 수집 출처 요약, AI 번역 안내) > 계정(로그인만: 로그아웃, 계정 삭제). `/settings` 경로는 공지 버튼·알림 안내가 그대로 씀 |
| `account-delete` | 계정 삭제 | 지워지는 것(개수) + 확인 체크 > 삭제 > 결과 화면. iOS Apple 만 다시 로그인 + 토큰 철회 (#241) |
| `collect-sources` | 수집 출처 | 요약(N곳 모두 정상 / N곳 중 M곳 지연: 마지막 시도 실패·아직 못 모음) > 출처별 지역·종류·마지막 갱신 (#230) |
| `articles/[articleId]` | 기사 상세 | AI 브리핑(한 줄 결론, 무슨 일, 왜 중요, 영향 대상, 대응 — 없으면 이전 요약 카드), 확인된 정보, 대응 모아보기(공식 대응 > 확인된 취약점 정보 > 관련 기사, 비면 함께 보면 좋은 소식), 아래 줄 원문 보기·원문 링크 복사·공유 (계정 기능이 열리면 아래 로그인 절 #240). `?focus=responseGuide` 면 대응 모아보기로 내려감 |
| `alert-level` | 사이버위기 경보 | 지금 단계(5단계 막대, 시작일, 한 줄 뜻) > 이번 주 위협 숫자 3개(악용 중 KEV·긴급·KISA 보안공지, 누르면 목록) > 해외 지표(CIS MS-ISAC, SANS InfoCon) > 변경 이력(최근 5건 > 더 보기). KISA 경보단계 글을 누르면 기사 상세 대신 여기로 |
| `search` | 검색 | 글자·의미 검색, 요즘 키워드 |
| `browse/[browseKey]` | 모아 보기 | 주제·출처·키워드별 목록 |
| `notifications` | 알림함 | 알림 \| 공지사항 (`?segment=NOTICE`), 알림은 날짜별 묶음. 행은 종류 아이콘 타일(새 글 점) > 대표 제품·회사 + 외 N건 > 한 줄 결론(없으면 대표 기사 제목) > 지표 배지(종류, 악용 중, 최고 CVSS), 새 글은 행 바탕을 옅게 (#124). 탭 머리 종 아이콘·설정에서 들어옴 |
| `notifications/[notificationId]` | 알림 상세 | 왜 알렸는지(종류별 설명) > 담긴 소식 (종류별 구역) > 소식마다 대응 안내 카드 (이렇게 대응해요, 공식 대응 첫 건, 대응 모아보기 N건 보기, 셋 다 없으면 카드 없이 기사 행만). 아침 요약(`DIGEST`)은 타일 > 꼭 볼 것 > 분야별 펼치기 |
| `interests` | 관심 기술 | 제품(검색 + 인기 묶음)·분야·생태계 고르기, 어제 기준 알림 추정, 저장하기 (#93) |
| `papers/[paperId]` | 논문 상세 | 분야 배지 > 한국어 제목 > 원문 제목 > 저자 > 학회·날짜 > 요약 칸(한 줄·핵심 3개 / 대기 / 요약 실패·초록 없음은 안내만) > 출판본 보기, 아래 고정 "공식 출판처에서 보기"(외부 브라우저). 초록 원문·PDF 없음 |
| `papers/trends` | 주간 연구 흐름 | 주 고르기 칩 > 주 전체 편수 타일 > 분야 막대(지난주 대비) > 분야별 트렌드 단락·대표 논문. `?weekStartDate=` |
| `papers/digest/[notificationId]` | 새 논문 묶음 | 푸시 `PAPER_DIGEST` 를 누르면 열림 (알림함 목록에는 없음) |
| `notices/[noticeId]` | 공지사항 상세 | 제목, 날짜, 이미지, 본문, 버튼 (앱 화면 또는 웹 주소, #130) |

- 버전·수치는 서버가 준 값만 보여 준다 (앱에서 만들지 않음). AI 가 쓴 부분에는 AI 표시를 붙인다.
- 알림(`expo-notifications`)은 `data/sources/device-notification-client.ts` 한 곳에서만 부른다.
- 앱 실행 시 공지 모달 (#130, `features/notice-modal`): 화면 스택 준비 뒤 잠시 > `GET /api/v1/notices/modal?platform=` > "일주일간 보지 않기"(`secbrief.noticeModalSnoozes`, 번호+판 키, 7일) 하지 않은 첫 건 1개. 한 실행에 1번, 조회·저장 실패는 조용히 넘겨 시작을 막지 않는다. 보임·닫기·보지 않기·버튼 누름은 `modal-events` 로 횟수만 보낸다. 모르는 앱 경로 버튼은 숨긴다 (`notice-call-to-action-target.ts`, 서버 `NoticeAppRoutePolicy` 와 같음). 대화상자는 `SbDialog`, 이미지는 `SbContentImage` (못 불러오면 글만).
- 앱 열림 집계 (#354, `features/app-open`): 시작·앞으로 올 때 서울 날짜마다 1번 `POST /api/v1/app-opens` (첫 실행 날짜·플랫폼만, 식별값 없음). 실패는 조용히 넘기고 다음 실행·복귀 때 다시. 개발 빌드·시뮬레이터는 https 서버로 보내지 않아, 확인할 때는 `EXPO_PUBLIC_API_BASE_URL` 을 로컬 http 서버로 둔다.
- 기기 저장(`AsyncStorage`)은 `data/sources/device-json-storage.ts` 한 곳에서만 부른다. 저장 키는 `DEVICE_STORAGE_KEYS` 에 모은다.
- 공유는 시큐브리프 링크 `https://api.secbrief.suhsaechan.kr/a/{id}` 를 보낸다 (`core/config/share-link-config.ts`, 원문 링크는 넣지 않음, #94). 원문 링크는 상세의 링크 복사 버튼(`expo-clipboard`, 토스트 확인)으로만.
  앱이 있으면 유니버설 링크(`ios.associatedDomains`)·앱 링크(`android.intentFilters`, autoVerify)로 앱이 바로 열리고, `app/+native-intent.tsx` 가 `/a/{id}` 를 기사 상세로 바꾼다 (`incoming-link-route.ts`). 앱이 없으면 서버 미리보기 페이지가 열린다.
- 조회 재시도는 앱 전체 기본값 한 곳(`app/_layout` QueryClient + `core/error/app-failure` `shouldRetryQuery`): 1번만 1초 뒤, 찾지 못함·시간 초과는 다시 부르지 않는다 (#87).
- 알림 상세(`notifications/[id]`)·공지 상세(`notices/[id]`)는 받은 글 종류가 경로와 다르면 맞는 경로로 바꿔 연다 (`toDetailRouteForReceivedKind`).
- 알림을 누르면 `notification-target-route.ts` 가 열 곳을 정한다: `notificationKind=ACCOUNT_DELETION_NOTICE` 프로필 탭 (#299) > `targetScreen=alertLevel` 경보단계 화면 (#87) > `articleId` 기사 상세 > `notificationKind=NOTICE` 공지 상세 > `notificationId` 알림 상세 > `QUIET_HOURS_DIGEST` 알림함 > 이전 서버의 `targetTab`. 이동은 화면 스택이 준비된 뒤 (`use-is-root-navigator-ready`).
- 알림함 읽음 기록(본 번호·연 글)과 방해 금지 시간은 기기에만 둔다 (`secbrief.notificationReadState`, `secbrief.quietHours`). 방해 금지 시간은 알림 기기 등록(`PUT /api/v1/push-devices` 의 `quietHours`)으로 서버에도 보낸다.
- 알림 피드백 (#165): 알림 상세(긴급·아침 요약) 맨 아래 "도움됐어요 · 관련 없어요" 줄, 알림함 긴급 알림 행 오른쪽 아래 관련 없어요 버튼. 관련 없어요는 사유 시트(서버 사유 목록, 행 1번 누름 = 보냄) > 결과 시트(보내게 한 관심 기술마다 알림 받기 알약: 서버 `isSubscribed` 연결을 기기 관심 기술에 맞춰 켜진 상태로 보이고, 끄면 문구도 바뀜. 관심 기술 밖 종류면 알림 설정 열기). 토큰은 권한이 있을 때만 붙인다(`findPushTokenWithoutAsking`). 문구는 `notification-feedback-texts.ts` 한 곳.
- 알림 종류 문구(이름·배지·알린 이유)와 종류 아이콘(`icon`, 공지·아침 요약은 `NOTIFICATION_KIND_ICONS`)은 `features/notifications/alert-category-texts.ts` 가 단일 원본이다. 타일은 디자인 시스템 `SbKindIconTile` 하나, 행·상세 머리 값은 `notification-headline-view.ts` 하나로 만든다 (서버 `highlight`, 이전 서버면 서버 제목·대표 기사 제목, #124).
- **분류 태그(기술 분야·생태계·제품·제품 묶음)는 서버 카탈로그가 단일 원본이다 (#93).** `GET /api/v1/catalog/tags` 를 ETag 로 받아 기기에 저장(`secbrief.tagCatalog`)하고 앱 시작·앞으로 올 때 다시 묻는다 (`TagCatalogSyncEffect`). 앱에 목록·이름·묶음을 쓰지 않는다. 모르는 code 는 그리지 않는다.
- 관심 기술·받는 방식은 기기에 저장(`secbrief.alertInterests`, `secbrief.alertDigest`)하고 기기 등록 때 서버에도 보낸다. 서버가 돌려준 code(지워진 것은 빠짐)로 기기 값을 맞춘다. 알림을 못 쓰는 기기(웹)는 기기에만 저장해 내 기술 칩에만 쓴다.
- 경보단계 문구(국내 5단계 이름·색조·뜻, 해외 지표 이름·단계별 뜻)는 `features/alert-level/alert-level-texts.ts` 가 단일 원본이다. 뜻은 KISA·CIS·SANS 공개 안내를 짧게 옮긴 것만 쓴다. 단계 색은 `alertLevel*` 토큰 5개(`SbLevelGauge`).
- 기사 상세는 AI 글(요약·핵심)이 하나도 없으면 요약 카드를 숨기고 확인된 정보·원문 보기로 바로 이어진다. 서버가 `isSummaryPending: true` 를 준 기사만 그 자리에 "AI 요약을 준비하고 있어요" 카드를 보인다 (#87). `summaryPendingReason`(`DAILY_LIMIT`·`AI_BUDGET`)이 있으면 "나중에 요약해요" 안내와 카드 안 원문 보기 버튼을 보인다 (#252).
- 원문 변경 문구(바뀐 내용 줄·철회·다시 쓰는 중 안내·EPSS 줄)는 `features/article-detail/article-source-change-view.ts` 가 단일 원본이다 (#153). 변경 라벨·값은 서버가 준 그대로, 앱은 `이전 → 지금 · 날짜`로 잇기만 한다. 목록 "업데이트" 배지는 `sourceChangedAt` 7일 안, 철회면 "철회됨".
- CVE 변경 알림 (#327, `features/cve-subscription`): 검색창에 CVE 번호를 치면 결과 맨 위, 기사 상세(CVE 기사)에 "변경 알림 받기" 알약(`CveSubscribeHeader`, 계정 기능이 닫혀 있으면 숨김), 프로필 관심 사안 아래 "변경 알림 받는 CVE" 목록. API 는 `data/sources/cve-subscription-source.ts` 한 곳, 번호 판정 `cve-id.ts`(서버 `CveIdPolicy` 와 같은 범위), 문구 `cve-subscription-texts.ts` 한 곳. 알림 `CVE_CHANGE` 는 기기 전용이라 알림함 목록에 없고 `articleId` 로 기사 상세(바뀐 내용)를 엶. 원문 변경 종류에 `KEV_LISTED`(악용 확인 등재) 추가.
- 대응 모아보기 문구(구역 이름·설명·묶인 이유)는 `features/response-guide/response-guide-texts.ts` 가 단일 원본이다. 행은 `ResponseGuideRow` 하나를 기사 상세와 알림 상세가 함께 쓴다.
- 논문 (#193): API 는 `data/sources/paper-source.ts` 한 곳, 분야 이름은 서버 `GET /api/v1/papers/topics` 만 쓴다 (앱에 분야 목록·이름을 두지 않음). 새 논문 묶음 알림 설정은 기기(`secbrief.paperDigest`)와 `PUT /api/v1/push-devices/paper-digest` 에 저장하고, 문구·켜기 규칙은 `features/papers/paper-digest-view-state.ts` 한 곳 (빈 분야 목록 = 모든 분야, 기본 꺼짐).
- 시각 선택기는 디자인 시스템 `SbTimePickerRow` 한 곳: iOS 행 안 SwiftUI 선택기(`@expo/ui/swift-ui` `DatePicker`, 읽기 도우미 문구를 선택기에 붙임, #119), Android 시각 창(`@expo/ui/community/datetime-picker`), 웹은 글자만.

- 홈 화면 위젯 (#325, `docs/superpowers/specs/2026-12-06-home-widget-design.md`): 오늘 긴급 취약점 수 + 최근 긴급 1건. 공식 `expo-widgets` 가 아니라 직접 만든 네이티브 위젯이다 (위젯이 서버를 직접 불러 30분마다 갱신해야 하고, 눌러서 기사를 열어야 해서). 서버 `GET /api/v1/widget/summary` 1번 호출, 실패하면 마지막 값 + 기준 시각, 값이 없으면 안내 + `APP_NETWORK`. 누르면 `secbrief:///a/{id}` (앱 `+native-intent` 가 기사 상세로).
  원본은 `native-widgets/` 와 `plugins/home-widget/widget-settings.js`(주소·주기·색) 뿐이고, 서버 주소는 앱과 같은 `EXPO_PUBLIC_API_BASE_URL`, 색은 `brand/brand-colors.json` 에서 plugin 이 생성한다.
  Android 위젯은 항상 들어간다. **iOS 위젯 확장은 `SECBRIEF_IOS_WIDGET_ENABLED=true` 일 때만** prebuild 가 만든다 (기본 꺼짐): 확장은 별도 번들 ID `kr.suhsaechan.secbrief.UrgentWidget` 와 프로파일이 필요해서, Apple Developer 준비가 끝나기 전에 켜면 TestFlight archive 가 실패한다.

- 광고 (#231, `docs/superpowers/specs/2026-12-01-admob-design.md`): 소식 탭 목록에만 네이티브 광고(앱 아이콘 `SbAdIcon` + 글, 대표 이미지 없음: 정책상 필수 아님. 앞 6건 뒤 첫 광고, 15건 간격, 최대 3개, `features/ads/feed-ad-slots.ts`). 기사 상세·전면·앱 시작 광고 없음. 시작 순서는 서버 스위치(`GET /api/v1/ads/config`, 관리자 `AD_ENABLED`, 기본 꺼짐) > UMP 동의 > iOS ATT > SDK 시작 (`AdLaunchEffect`). 광고 SDK import 는 `features/ads/ad-sdk.ts`·`feed-native-ad.tsx` 두 곳만, 둘 다 `.web` 대체 파일이 있음. 광고 단위 ID 는 `core/config/ad-config.ts`(개발 = Google 테스트 단위), 앱 ID 는 app.json 플러그인 (지금은 Google 샘플, 출시 전 교체).

의존 방향: `core ← data ← features · design ← app`. 계층 밖은 `@/계층/...` 로만 import 한다.

## 푸시 알림 설정

앱 설정값은 `mobile/.env` 한 곳에 둔다 (커밋 안 함, 빌드 워크플로는 `ENV_FILE` 비밀값으로 만든다).

| 값 | 뜻 |
|---|---|
| `EXPO_PUBLIC_EAS_PROJECT_ID` | Expo 프로젝트 `@suhsaechan/secbrief` 의 ID. 없으면 알림을 쓸 수 없는 상태로 빌드된다 |
| `IOS_PUSH_APS_ENVIRONMENT` | iOS 푸시 권한 (`production`). 배포 프로파일에 Push Notifications 가 들어 있어야 한다 |

- 발송 인증정보는 Expo 프로젝트에 등록돼 있다: Android 는 FCM 발송 전용 서비스 계정 `secbrief-push-sender`, iOS 는 팀 APNs 키.
- 키를 바꾸면 Expo 프로젝트의 인증정보도 다시 등록한다 (앱 재빌드는 필요 없음).
- 서버는 `secbrief.push.expo.experience-id` 로 우리 프로젝트 토큰만 받는다 (`server/CLAUDE.md`).

## 로그인 (#127·#239)

- 공급자: 카카오(서버 1회용 nonce > SDK ID 토큰 > 서버 커스텀 토큰 > `signInWithCustomToken`), Apple, Google. 보일 공급자·계정 기능 여부는 `GET /api/v1/auth/providers`.
- 카카오 네이티브 앱 키: `mobile/.env` 의 `EXPO_PUBLIC_KAKAO_NATIVE_APP_KEY` (빌드 워크플로는 `ENV_FILE` Secret). 없으면 URL 스킴 plugin 을 빼고 카카오 버튼을 숨긴다.
- 로그인 버튼 묶음은 `features/account/sign-in-button-list` 하나 (로그인 시트·프로필 안내 카드).
- 로그아웃 상태에서 저장·좋아요·관심 있어요는 `runWhenSignedIn`(`features/account/sign-in-gate`)으로만 부른다. 버튼을 보일지는 `useIsAccountFeatureAvailable()`.
- 저장·좋아요·관심 있어요 (#240): 기기에 저장하지 않고 계정 값만 (저장 목록은 화면 캐시, 좋아요·관심은 상세 캐시의 `viewer`), 낙관적 갱신 > 실패하면 되돌림 + 에러 코드 토스트. 부품은 `features/article-reactions`. 계정 기능이 열리면 상세 아래 줄은 원문 보기·좋아요(0이면 숫자 숨김)·저장·공유, 원문 링크 복사는 상세 머리 출처 줄, 관심 있어요 알약은 같은 사건 보도 머리(묶음이 없으면 CVE 기사에만 "CVE 소식" 머리), 목록 카드에는 저장만(큰 카드·중간 카드의 머리 줄 오른쪽 끝, `SbCardMetaAction`; 조밀한 행에는 없음).
- 푸시 연결 해제: 로그인 상태 등록·로그인 응답의 `unlinkKey` 를 SecureStore 에 두고(`push-unlink-service`), 로그아웃은 대기 목록에 넣은 뒤 `POST /api/v1/push-devices/unlink`. 실패하면 다음 앱 실행·기기 등록·로그인 전에 다시, 성공하면 폐기(서버는 틀린 키에도 204), 계정 삭제는 지금 키 폐기.
- 옮기기 답을 받기 전(`isDeviceStateDecisionPending`)에는 계정 값으로 기기를 덮거나 기기 값을 계정에 보내지 않는다.

## 앱 아이콘

원본은 `brand/app-icon-source.png` 한 장이다 (단색 배경 위 무늬, 1024 이상 정사각형). `assets/images/` 의 사본 7개는 스크립트가 만든다.

```bash
python3 brand/generate_platform_assets.py   # 레포 루트에서 실행 (Python 3 + Pillow)
```

| 사본 | 쓰는 곳 |
|---|---|
| `icon.png` | iOS 아이콘, Android 7 이하 아이콘 (1024, 알파 없음) |
| `android-icon-foreground.png` · `-background.png` · `-monochrome.png` | Android 적응형 아이콘, 테마 아이콘 |
| `splash-icon.png` | 시작 화면 (밝은·어두운 바탕 공용 둥근 타일) |
| `notification-icon.png` | Android 알림 아이콘 (흰 실루엣) |
| `favicon.png` | 웹 |

- 사본을 손으로 고치지 않는다. 아이콘을 바꿀 때는 원본 한 장을 바꾸고 스크립트를 다시 돌린다.
- 원본 배경은 `brand-colors.json` 의 `appIconBackground` 와 같은 계열의 단색이어야 한다 (아니면 스크립트가 거부). 배경색을 바꾸면 `app.json` 도 함께 바꾼다.
- iOS 는 `ios.icon` 없이 맨 위 `icon` 을 쓴다.

## 규칙 (ESLint 와 리뷰로 지킴, tests/architecture 는 계층 의존 방향·API 호출 위치·디자인 진입점만 검사)

- 화면(`app`, `features`)에 색·글꼴·글자 크기·간격·모서리·지속시간 숫자를 직접 쓰지 않는다. 토큰이 없으면 토큰을 먼저 추가한다.
- 탭 화면 머리는 `SbMasthead` 한 줄(제목 > 날짜·건수 라벨 > 검색·알림, 높이 72, #244)이다. 폭이 모자라면 라벨만 말줄임하고 제목·44 버튼은 줄이지 않는다.
- 움직임은 디자인 시스템 부품만 쓴다: 등장 `SbEntrance`·`SbListEntrance`, 조건부 구역 `SbReveal`, 누름 `SbPressable`, 로딩 `SbLoadingSkeleton`, 저장 확인 `showSbToast`. 화면에서 Reanimated·`withTiming`·`Easing`·`entering=` 직접 사용 금지. 값은 `sbMotion` 토큰 한 곳, 동작 줄이기가 켜져 있으면 바로 바뀐다.
- 빈 상태·오류 그림은 `SbEmptyState`(`illustration`)·`SbErrorState`(에러 코드로 연결 끊김/문제 생김 자동 선택)로만 쓴다. 원본은 `assets/illustrations/*.webp` (408px, 밝은·어두운 바탕 공용, 40KB 이하), 목록은 `sb-state-illustration-sources.ts` 한 곳. 새 그림은 `pro-image` 로 같은 세트 그림을 참고로 그린다.
- 소식 그림: 실제 대표 이미지 우선. 이미지가 없거나 못 불러오면 큰 카드(홈 주요 소식 레일·소식 탭 대표 카드·긴급 타일)는 주제 커버(`SbArticleCover` > `SbTopicCover`: 주제 색조 판 + 3D 주제 그림, 기사 id 로 주제당 3장 중 하나), 목록 행은 글만(제목 전체) (#125). 원본은 `assets/topic-covers/*.webp` (주제 15종 x 3장, 투명 960x480, 60KB 이하), 목록은 `sb-topic-cover-sources.ts` 한 곳, 소식 주제 > 커버 주제는 `features/articles/article-cover.ts` 한 곳.
- 글자는 `SbText` 만 쓴다 (한글 낱말 단위 줄바꿈이 여기 한 곳에 있다). `Text` 직접 사용 금지. 고정폭 글자(시각 줄 등)의 한글 덩어리는 `SbText` 가 같은 굵기 비례폭 글꼴로 그린다 (D2Coding 한글 여백 때문에 "1시간  전"처럼 벌어짐, #182).
- 다크 판정은 `useSbTheme` 한 곳. 테마 색이 필요한 스타일은 `useSbStyles(createStyles)`.
- `style` 에 객체를 직접 쓰지 않는다. `StyleSheet` 로 이름을 붙인다.
- 화면은 디자인 시스템을 `@/design` 진입점으로만 import 한다.
- 색을 바꿀 때는 `brand/brand-colors.json`, `src/design/tokens/sb-colors.ts`, `app.json` 을 함께 바꾼다.
- 글꼴 이름은 굵기마다 따로다 (`sbFontFamily`). `fontWeight` 로 굵기를 고르지 않는다.
- 글자 토큰 줄높이는 글꼴 기본 줄높이 이상이다 (SecBriefSans 1.194em, Mono 1.16em). 낮으면 iOS 는 글자 위, Android 는 아래가 잘린다 (#244). 줄높이·글자 크기는 `sb-typography.ts` 에서만 정한다. 촘촘한 줄 간격이 필요하면 줄높이를 낮추지 말고 부품 안에서 줄을 겹친다.
- 글꼴 파일은 `brand/generate_font_subsets.py` 생성물이다. 손으로 바꾸지 않고 원본(`brand/fonts/source`)에서 다시 만든다. 네이티브는 앱에 내장, 웹만 실행 중에 불러온다 (첫 화면을 막지 않음).
- 화면 문구는 한국어 해요체. 오류 화면에는 에러 코드를 함께 보여 준다.
- 패키지는 `npx expo install <이름>` 으로만 추가한다 (SDK 에 맞는 버전).

## 검증

```bash
npx tsc --noEmit          # 타입 검사
npx eslint .              # 린트 (expo lint 는 ESLint 9 를 거부해 직접 실행)
npx jest                  # 규칙 테스트
npx expo export --platform web   # 묶이는지 확인 (결과 dist/)
npx expo start --web      # 웹 미리보기
```

- 스토어 평점 요청 (#345, `features/store-review`): 직접 만든 별점 화면·사전 질문 없이 스토어 앱 안 평점 창만 쓴다 (Apple·Google 정책). 기사 상세에서 목록으로 돌아올 때, 첫 실행 3일 이상 · 읽은 기사 5개 이상 · 이번 실행에 API·JS 오류 없음 · 한 실행 1번 · 같은 버전 1번 · 지난 요청 뒤 120일. 조건 값은 `store-review-decision.ts`, `expo-store-review` 는 `data/sources/device-store-review-client.ts` 한 곳에서만 부른다.
