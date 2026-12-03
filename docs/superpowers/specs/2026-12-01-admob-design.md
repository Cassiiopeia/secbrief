# AdMob 광고 도입 설계 (#231)

- 이슈: https://github.com/Cassiiopeia/secbrief/issues/231
- 상태: 앱·서버 연결 완료, AdMob(chancamera123) 앱·광고 단위 등록과 실제 ID 반영 완료 (2026-12-03). 스토어 신고·`AD_ENABLED` 켜기는 출시 때
- 원칙: 읽기를 끊지 않는다. 광고는 소식 목록 사이 한 줄짜리 네이티브 광고만. 기사 상세·앱 시작·화면 전환에는 넣지 않는다.

## 1. 연동 방식 비교

| 안 | 내용 | 판단 |
|---|---|---|
| **A. `react-native-google-mobile-ads` 17.x + Expo config plugin** | Invertase 유지, Expo 플러그인(app.json)으로 앱 ID·SKAdNetwork·측정 지연 설정, UMP 동의(`AdsConsent`)·네이티브 광고(`NativeAdView`) 내장. peer: expo ≥47, RN ≥0.86 (우리 SDK 58 / RN 0.88 충족) | **채택**. 이미 쓰는 Expo prebuild 흐름 그대로, 동의·네이티브·테스트 ID 를 한 패키지로 |
| B. `expo-ads-admob` | Expo SDK 46 에서 제거됨 | 불가 |
| C. 네이티브 모듈 직접 작성 | Google Mobile Ads SDK 를 Swift·Kotlin 으로 감쌈 | 유지비 큼, 이득 없음 |
| D. 다른 광고망 (AppLovin MAX 등) | 미디에이션 중심 | 소유자의 다른 앱이 모두 AdMob. 계정·지급 한 곳 유지 |

추적 허용 묻기(ATT)는 `expo-tracking-transparency` 로 한다 (권한 문구 단일 원본: app.json 플러그인 `userTrackingPermission`).

## 2. 광고 형식과 자리

| 자리 | 형식 | 규칙 |
|---|---|---|
| 소식 탭 목록 | 네이티브 광고 (앱 아이콘 + "광고" 배지·광고주 > 제목 2줄 > 설명 1줄 > 행동 버튼, 대표 이미지 없음) | 앞 6건 뒤 첫 광고, 그 뒤 15건마다, 목록 하나에 최대 3개 |
| 홈, 취약점, 탐색, 논문, 검색, 더보기 | 없음 | 1차 범위 밖 (소유자 질문 4) |
| 기사·논문·알림 상세 | **없음** | 읽는 화면 위쪽·본문 사이 금지 |
| 앱 시작·화면 전환 | **없음** | 전면(interstitial)·앱 오프닝 광고 쓰지 않음 |

- 네이티브를 고른 이유: 배너는 고정 높이 그림이라 행 사이에서 튐. 네이티브는 조밀한 행과 같은 여백·구분선·글꼴로 그려 목록 결이 유지됨.
- 그림·영상(Media) 자산은 쓰지 않음: 목록 행은 글만 보이는 규칙(#125)과 맞추고 데이터·스크롤 부담을 줄임. 광고 표시("광고" 배지)와 AdChoices 는 정책상 필수라 유지.
- 광고를 못 불러오면 칸을 그리지 않음 (빈 자리 없음).
- 빈도 상한: 앱 쪽 목록당 3개. AdMob 콘솔 광고 단위 빈도 제한(예: 사용자당 시간당 노출)은 단위를 만들 때 함께 정함 (소유자 질문 5).

## 3. 동의·추적·시작 순서

```mermaid
flowchart TD
    A(["앱 시작"]) --> B["GET /api/v1/ads/config"]
    B --> C{"isAdEnabled?"}
    C -->|아니오·실패| Z(["광고 없음, 동의 창 없음"])
    C -->|예| D["Google UMP 동의<br/>gatherConsent"]
    D --> E{"canRequestAds?"}
    E -->|아니오| Z
    E -->|예| F["iOS 추적 허용 묻기 ATT"]
    F --> G["mobileAds().initialize()"]
    G --> H(["소식 목록에 네이티브 광고"])
```

- UMP: GDPR(EEA·영국)과 미국 주법 메시지는 AdMob 콘솔 "개인 정보 보호 및 메시지"에서 만든다. 앱은 `gatherConsent()` 만 부른다.
- `privacyOptionsRequirementStatus = REQUIRED` 인 지역에서만 더보기 앱 정보에 "광고 개인정보 설정" 행을 보이고 `showPrivacyOptionsForm()` 을 연다 (Google 필수 진입점).
- `delayAppMeasurementInit: true`: 동의 전에는 측정을 시작하지 않음.
- ATT 는 UMP 다음에 묻는다 (Google 권장 순서). 거부해도 맞춤이 아닌 광고가 나옴.

## 4. 개발·출시 ID

| 값 | 원본 | 개발 빌드 | 출시 빌드 |
|---|---|---|---|
| 앱 ID (Android·iOS) | `mobile/app.json` 플러그인 `react-native-google-mobile-ads` | Google 샘플 앱 ID | **출시 전 실제 앱 ID 로 바꿈** |
| 네이티브 광고 단위 | `mobile/src/core/config/ad-config.ts` | `TEST_NATIVE_AD_UNIT_IDS` (Google 테스트 단위) | `FEED_NATIVE_AD_UNIT_IDS` (비어 있으면 광고 안 부름) |

- `__DEV__` 로 고른다. 테스트(`feed-ad-slots.test.ts`)가 출시용 칸에 테스트 단위를 넣지 못하게 막는다.
- 앱 ID 는 비어 있으면 Android SDK 가 시작 때 죽으므로 샘플 ID 를 둔다. 출시 빌드에 샘플 앱 ID 가 남으면 광고 수익이 없음 > 출시 체크리스트 1번.

## 5. 원격 끄기

- 서버 `ConfigKey.AD_ENABLED` (묶음 "앱 광고", 기본 **false**). 관리자 `/admin/settings` 에서 켜고 끔. 30초 안에 서버 반영, 앱은 다음 실행 때 읽음.
- `GET /api/v1/ads/config` > `{ "data": { "isAdEnabled": false } }` (인증 없음). 조회 실패·모양 다름 = 꺼짐.
- 꺼져 있으면 앱은 동의 창도 띄우지 않고 SDK 도 시작하지 않음 > 출시 뒤에도 소유자가 켜기 전까지 광고·동의 창 없음.

## 6. Android 권한 · 스토어 신고

| 항목 | 지금 | 광고 도입 후 |
|---|---|---|
| `com.google.android.gms.permission.AD_ID` | 없음 (이전 출시는 권한 없이) | Google Mobile Ads SDK 가 매니페스트에 넣음 (`expo config` 확인 완료) |
| Play 콘솔 "광고 ID" 선언 | — | "예, 광고 목적" 으로 선언 (AD_ID 권한이 있는데 선언이 없으면 제출이 막힘) |
| Play "광고 포함" | 소유자 메모: 예로 선언돼 있음 | 그대로 예 |
| Play 데이터 보안 | 수집: 기기 ID(푸시 토큰) | 추가: **기기 또는 기타 ID(광고 ID)** 수집·공유, 목적 광고·마케팅, 부정 방지·보안, 분석 / **대략적인 위치**(IP 기반) / **앱 상호작용**(광고 노출·클릭). 처리: Google(AdMob) 제3자 공유, 전송 중 암호화 |
| App Store 개인정보 라벨 | 추적 없음 | 추가: **추적에 사용** — 기기 ID(IDFA), / 사용자와 연결되지 않음 — 대략적인 위치, 제품 상호작용, 광고 데이터, 진단. "추적함" 선언 > ATT 묻기 필수 |
| iOS Info.plist | — | `GADApplicationIdentifier`, `SKAdNetworkItems` 50개(Google 3p 목록 2026-01-30 판), `NSUserTrackingUsageDescription`, `GADDelayAppMeasurementInit` |
| 연령 등급 | — | 광고 포함으로 다시 답함 (App Store 연령 등급 질문지) |

스토어 신고는 **출시 때 함께** 바꾼다 (지금 바꾸면 현재 출시본과 어긋남). 앱 출시는 소유자가 "배포해줘" 할 때만.

## 7. 개인정보처리방침 · app-ads.txt

- `site/privacy.html`: 3-1 항(광고) 추가 — Google 이 처리하는 정보, 동의·거부 방법(UMP, ATT, Android 광고 ID 설정), 앱 설정 "광고 개인정보 설정". Pages 는 `main` 푸시 때 게시 (다음 릴리스).
- app-ads.txt: 개발자 웹사이트가 `https://cassiiopeia.github.io/secbrief/` 라 루트 `https://cassiiopeia.github.io/app-ads.txt` 를 크롤링함. 그 파일(레포 `Cassiiopeia/cassiiopeia.github.io`)에 이미 `google.com, pub-2025665624324395, DIRECT, f08c47fec0942fa0` 가 있음 = chancamera123 AdMob 게시자. **chancamera123 계정에 등록하면 추가 작업 없음.** chan4760 계정을 쓰면 그 게시자 줄을 더해야 함.
- 스토어 등록정보의 개발자 웹사이트가 `cassiiopeia.github.io` 도메인인지 출시 때 확인.

## 8. AdMob 계정 현황 (2026-12-01 읽기만 확인)

| 계정 | 게시자 ID | 앱 | 상태 |
|---|---|---|---|
| chancamera123 | pub-2025665624324395 | passQL·이룸·이어폰 위치 알림·롬롬 (각 Android·iOS) 8개 | 모두 준비됨·광고 게재 중, 스토어 연결 |
| chan4760 | pub-4452677329657064 | 롬롬(Android), 이룸(iOS), 이룸(ELUM)(Android), 이어폰위치알림(Android) 4개 | 모두 검토 필요·광고 게재 제한, Android 스토어 미연결 |

권장: **chancamera123** (실제 수익 계정, Play 소유 계정, app-ads.txt 일치). 두 계정 모두 AdMob 이 있어 등록은 소유자 확인 뒤.

등록할 것 (확인 뒤):
1. 앱 2개: Android `kr.suhsaechan.secbrief` (Play 연결), iOS App Store id `6837211510`
2. 광고 단위 2개: 각 앱 "네이티브 고급" 1개 (이름 `secbrief-feed-native`)
3. 받은 앱 ID > `app.json`, 단위 ID > `ad-config.ts` `FEED_NATIVE_AD_UNIT_IDS`
4. "개인 정보 보호 및 메시지": GDPR·미국 주법 메시지에 시큐브리프 앱 추가 (계정에 기존 메시지가 있으면 앱만 추가)
5. 지급·세금 정보는 계정 단위라 기존 계정이면 새로 넣을 것 없음 (새로 요구되면 소유자가 직접)

## 9. 로그인(#127)과의 관계 — 결정하지 않음

- 로그인한 사용자는 광고를 끌지 (광고 없음 혜택), 아니면 모두 같게 둘지 > 소유자 질문 1
- 끈다면 판정은 서버 응답(`/api/v1/ads/config` 에 계정 토큰을 붙여 `isAdEnabled` 를 계정별로)으로 할지, 앱에서 할지 > 그때 설계

## 10. 출시 때 바꿀 것 (체크리스트)

1. ~~app.json 앱 ID~~ (완료 2026-12-03)
2. ~~광고 단위 ID~~ (완료 2026-12-03)
2-1. Play 공개 뒤 AdMob Android 앱에 "스토어 추가" (Play 연결 > 검토)
3. Play: 광고 ID 선언, 데이터 보안 양식(6장), 광고 포함 확인
4. App Store: 개인정보 라벨(6장), 연령 등급 다시 답하기, 심사 메모에 ATT 안내
5. `main` 릴리스로 `privacy.html` 게시 확인
6. 앱 출시·스토어 반영 확인 뒤 관리자 설정 `AD_ENABLED` 켜기 (켜기 전에는 광고·동의 창 없음)
7. 실기기에서 EEA 디버그 지역(`debugGeography`)으로 동의 화면, iOS ATT 창, 목록 광고 확인

## 11. 소유자 질문

1. 시큐브리프를 **chancamera123** AdMob 에 등록해도 될까요? (권장)
2. 로그인(#127) 사용자는 광고를 끌까요?
3. 광고 자리: 소식 탭 목록만(지금 구현)으로 시작해도 될까요? 취약점 탭·홈까지 넓힐까요?
4. 빈도: 앞 6건 뒤 첫 광고, 15건 간격, 목록당 최대 3개 괜찮나요?
5. AdMob 콘솔 빈도 제한(사용자당 노출 상한)도 걸까요?

## 12. 하지 않는 것

전면·앱 오프닝·보상형 광고, 기사 상세 광고, 미디에이션, 분석 SDK(Firebase Analytics) 추가, 광고 제거 결제.

## 13. 소유자 결정과 등록 결과 (2026-12-03)

결정: 계정 chancamera123, 로그인 여부와 상관없이 모두에게 광고, 자리·빈도는 설계대로 + 콘솔 빈도 제한.

| 항목 | Android | iOS |
|---|---|---|
| AdMob 앱 ID | `ca-app-pub-2025665624324395~5586906464` | `ca-app-pub-2025665624324395~2912194551` |
| 스토어 연결 | 아직 없음 (Play 공개 목록에 없어 "스토어 미등록"으로 추가, 공개 뒤 "스토어 추가") | App Store `6837211510` 연결 |
| 광고 단위 `secbrief-feed-native` | `ca-app-pub-2025665624324395/8584604897` | `ca-app-pub-2025665624324395/4397947878` |
| 형식·미디어 | 네이티브 고급, 이미지만 (동영상 끔), 최소 eCPM Google 최적화 | 같음 |
| 상태 | 검토 필요 (스토어 추가 뒤 검토) | 검토 필요 (app-ads.txt 인증 > 앱 검토) |

- **콘솔 빈도 제한**: 광고 단위 단위 제한은 네이티브에 "적용 불가". 대신 **앱 단위 게재빈도 설정**을 두 앱 모두 `1시간마다 사용자당 노출수 6회`로 켰다 (앱 규칙 목록당 최대 3개 + 콘솔 상한 2중).
- app-ads.txt 크롤링: AdMob 은 스토어의 개발자 웹사이트 도메인 루트를 본다. 지금 App Store 판매자 URL 은 `https://cassiiopeia.github.io/secbrief/` > `cassiiopeia.github.io/app-ads.txt` (이미 같은 줄 있음). `secbrief.suhsaechan.kr/app-ads.txt` 도 게시해 두어 스토어 웹사이트를 소개 사이트로 바꿔도 그대로 맞음. 크롤러는 광고 요청이 생긴 뒤 돌고, 도메인 변경 반영은 최대 7일.
- app-ads.txt: 개발자 웹사이트 `secbrief.suhsaechan.kr` 루트에 `site-src/site_content.py` `APP_ADS_TEXT` 로 게시. iOS 앱 추가 직후 인증은 "세부정보 불일치"로 실패 > 게시 뒤 AdMob "업데이트 확인" 다시 누름.
- 앱 ID 는 `mobile/app.json`, 광고 단위는 `core/config/ad-config.ts` 한 곳. 테스트가 샘플 게시자 ID·테스트 단위가 출시 경로에 들어가는 것을 막는다.
- **네이티브 정책 확인 (2026-12-03)**: 대표 이미지·영상은 필수 아님 — "A main video or image asset is not required." (https://support.google.com/admob/answer/6329638). 필수 표시 = 광고 표시(최소 15px)·제목·행동 버튼, **아이콘은 "Required if provided"**. iOS 는 대표 이미지를 보이려면 GADMediaView 필수 (https://developers.google.com/admob/ios/native/advanced), MediaView 최소 120x120. 광고 단위 미디어 유형은 이미지 / 동영상뿐이고 "미디어 없음" 선택지는 없음 (https://support.google.com/admob/answer/7187428). AdChoices 는 SDK 가 지정한 모서리에 얹음.
  - 결정: 대표 이미지는 그리지 않음 (정책상 허용, 120 이상 이미지는 조밀한 목록 결을 깸). 광고 단위는 이미지만 유지 (텍스트 전용 형식이 없음). 빠져 있던 **아이콘 자산을 추가** (`SbAdIcon` 40, 알림 종류 타일과 같은 크기·모서리), 오른쪽 위 AdChoices 자리 24 비움.
- 지급·세금: 이번 등록에서 요구 화면 없음 (기존 계정).
