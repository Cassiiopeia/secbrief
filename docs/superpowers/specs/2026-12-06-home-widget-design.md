# 홈 화면 위젯 설계: 오늘 긴급 취약점 수와 최신 1건 (#325)

사용자 위임("이슈 처리 완벽하게 다 끝내 놔")으로 승인된 것으로 보고 구현한다. 로드맵 근거는 #233 우선순위 1.
앱을 열지 않아도 오늘 긴급 취약점이 몇 건인지, 가장 최근 1건이 무엇인지 홈 화면에서 본다.

## 목표 · 범위

| 항목 | 내용 |
|---|---|
| 보이는 것 | 오늘 긴급 취약점 수 + 가장 최근 긴급 1건 제목 |
| 누르면 | 그 기사 상세 (없으면 앱 홈) |
| 데이터 | 서버 공개 API 1번 호출 (`GET /api/v1/widget/summary`, 인증 없음) |
| 실패 | 마지막 값 + 기준 시각을 그대로 보임 (서비스 원칙 5). 값이 한 번도 없으면 안내 + 에러 코드 |
| 플랫폼 | Android 앱 위젯(RemoteViews) + iOS WidgetKit 확장 (iOS 는 서명 준비 뒤에 켬, 아래) |

하지 않는 것: 설정 가능한 위젯(주제 고르기), 잠금 화면 위젯, 앱이 위젯에 값을 밀어 넣기, 위젯 안 로그인·개인화, Live Activity.

## 방식 선택: 공식 `expo-widgets` 를 쓰지 않는 이유

SDK 58 공식 패키지 `expo-widgets ~58.0.31` 의 문서와 패키지 소스(`npm pack`으로 직접 확인)를 근거로 정했다.

| 요구 | `expo-widgets` | 직접 만든 네이티브 위젯 |
|---|---|---|
| 앱을 안 열어도 값 갱신 | 위젯 JS 런타임에 네트워크·비동기가 없고 앱이 `updateSnapshot` 으로 밀어 줘야 함. Android 갱신 주기 `updatePeriodMillis="0"` | 위젯이 서버를 직접 불러 30분마다 갱신 |
| 눌러서 그 기사 열기 | iOS `widgetURL` 만 가능. Android 는 `Button` 누름이 앱 JS 리스너로만 가고 URL 을 못 연다 | 두 플랫폼 모두 `secbrief:///a/{id}` 로 연다 |
| 실패 시 마지막 값 | 앱이 마지막으로 민 값만 있음 | 위젯이 마지막 성공 값을 직접 저장 |
| 의존 | `@expo/ui` 를 `~58.1.0` 으로 올려야 함 (지금 `~58.0.29`) | 새 의존 없음 |

위젯 한 개에 맞는 직접 구현이 의존·검증 부담이 더 작다. 위젯은 공개 API 만 부르므로 앱과 값을 나눌 일이 없고, 그래서 iOS App Group 권한도 필요 없다.

## 서버

`GET /api/v1/widget/summary` (새, 공개, `ApiResponse.of`):

```json
{"data": {"urgentTodayCount": 3, "latestUrgent": {"id": 123, "title": "..."}}}
```

- `urgentTodayCount`: 서울 오늘 00:00 이후 게시된 긴급(`isUrgent`) 기사 중 철회되지 않은 것의 수
- `latestUrgent`: 72시간 안 가장 최근 긴급 기사 1건 (오늘 화면 `urgentItem` 과 같은 기준, 없으면 `null`). 제목은 AI 한국어 제목 > 원문 제목
- 왜 `/api/v1/today` 를 안 쓰나: 기사 26건 전체를 싣는 큰 응답이고, "오늘 긴급 수"가 없다 (`todayCount` 는 전체 건수)
- 구현: `WidgetSummaryQueryService`(SB-Domain-Advisory, 긴급 조건은 `ArticleSpecifications` 재사용) · `WidgetSummaryController`(SB-Web)
- 이용 집계: `ApiUsageGroup` 에 넣지 않는다 (위젯 갱신은 화면 요청이 아님. 경로가 `widget` 이라 기존 규칙상 집계 밖)
- DB 변경 없음 (마이그레이션 없음)

## 위젯 동작

- 갱신: Android `updatePeriodMillis=1800000`(OS 최소 30분) + 위젯을 추가하거나 기기를 다시 켤 때 한 번(시스템이 부름), iOS 타임라인 `.after(30분)`. 요청 시간 제한 4초 (Android `goAsync` 응답 한도 10초 안에 연결 4초 + 읽기 4초).
- 마지막 성공 값 저장: Android `SharedPreferences`, iOS 확장 안 `UserDefaults` (값·성공 시각).
- 문구 (해요체·긍정형, `secbrief://` 키 외 글자는 위젯 안에 있음):

| 상태 | 큰 글자 | 작은 글자 |
|---|---|---|
| 긴급 있음 | `3건` + 제목 | `긴급 취약점 · 14:30 기준` |
| 오늘 0건, 72시간 안 긴급 있음 | `0건` + 제목 | 위와 같음 |
| 긴급 없음 | `0건` | `지금은 긴급 소식이 없어요` |
| 갱신 실패 (마지막 값 있음) | 마지막 값 그대로 | `갱신하지 못했어요` + 줄바꿈 + `14:30 기준` (소형은 제목 1줄) |
| 갱신 실패 (값 없음) | `소식을 불러오지 못했어요` | `APP_NETWORK` (앱 오류 화면과 같은 코드) |

- 기준 시각이 오늘이 아니면 `12월 6일 23:40 기준` 처럼 날짜를 붙인다 (자정을 넘긴 오래된 값이 "오늘"로 보이지 않게).
- 누르면: 기사가 있으면 `secbrief:///a/{id}` (앱의 `+native-intent` 가 기사 상세로 바꿈. `https` 앱 링크가 아니라 앱 스킴이라 도메인 검증에 기대지 않음), 없으면 앱 열기.
- 색: `brand/brand-colors.json` 이 원본. 플러그인이 읽어 Android 색 리소스(`values`·`values-night`)와 iOS 색 상수를 만든다 (손으로 복사하지 않음).
- API 주소: 빌드 때 `EXPO_PUBLIC_API_BASE_URL` (앱과 같은 값)을 플러그인이 읽어 네이티브 설정에 넣는다.

## 앱 쪽 구조

- `mobile/plugins/home-widget/`: Expo config plugin (`index.js` 진입 > `android.js`, `ios.js`, `widget-theme.js`). `app.config.js` 의 plugins 에 추가
- `mobile/native-widgets/android/`: Kotlin(`UrgentWidgetProvider`, 서버 읽기·저장·그리기 분리), 레이아웃 XML (`widget_urgent.xml`), 위젯 정보 XML
- `mobile/native-widgets/ios/`: SwiftUI(`UrgentWidget.swift` 타임라인·화면, `UrgentSummaryClient.swift` 서버 읽기·저장), `Info.plist`
- 네이티브 폴더(`android/`, `ios/`)는 prebuild 생성물이라 손대지 않는다. 원본은 위 두 폴더뿐

## iOS 서명 (배포 전 준비물)

위젯 확장은 앱과 별도 번들 ID(`kr.suhsaechan.secbrief.UrgentWidget`)와 App Store 프로비저닝 프로파일이 필요하다.
지금 릴리스는 프로파일 1개(수동 서명) 구조라, 확장을 배포 빌드에 넣으려면 Apple Developer 에서 App ID·프로파일을 만들고
시크릿과 `ios_release.py` 서명 인자를 늘려야 한다 (사용자 계정 작업).

- 그래서 iOS 확장은 환경 변수 `SECBRIEF_IOS_WIDGET_ENABLED=true` 일 때만 prebuild 가 만든다. **기본은 꺼짐** (지금 배포 파이프라인이 깨지지 않음).
- 꺼짐이어도 Android 위젯과 서버 API 는 그대로 나간다. 코드·플러그인·검증은 iOS 도 끝내 두고, 켜는 일만 후속 이슈로 남긴다.
- 확장 대상 서명 설정은 플러그인이 수동 서명 + 프로파일 이름(`IOS_WIDGET_PROVISIONING_PROFILE_NAME`)으로 넣는다.

## 검증

- 서버: `./gradlew compileJava` + 새 서비스·컨트롤러 시험(DB, 고정 시계: 서울 자정 경계, 철회 제외, 72시간 경계, 제목 선택)
- 앱: `npx tsc --noEmit`, `npx eslint .`, `npx jest` (플러그인 순수 함수 시험: 색 변환, 매니페스트 수신기 더하기, 환경 변수 읽기)
- Android: 브랜치 테스트 APK 워크플로(Actions)로 컴파일 확인 > 에뮬레이터에서 위젯 추가·표시·실패 표시·누르기 확인
- iOS: prebuild 뒤 확장 대상만 시뮬레이터용으로 빌드 (`-target`, 서명 없음) + Swift 타입 검사

## 결정 기록

- 표시는 "오늘 긴급 수"와 "72시간 안 최근 긴급 1건" 둘이다. 이슈 문구의 "최신 1건"을 홈 화면 긴급 띠와 같은 기준으로 맞췄다.
- 위젯 크기: iOS 는 소형·중형(중형은 숫자 왼쪽, 제목 3줄 오른쪽). Android 는 한 벌 세로 배치(2x2 시작, 가로세로 조절).
- 앱이 위젯을 밀어 갱신하는 경로는 만들지 않는다 (위젯이 스스로 갱신하므로 앱 코드·JS 번들 영향이 없음).
