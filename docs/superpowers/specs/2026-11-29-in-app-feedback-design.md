# 앱 안 의견 보내기·버그 제보 설계 (#149)

## 목표

- 앱 안에서 의견·버그를 바로 보낸다. 사진(최대 3장)과 진단 정보를 함께 보낼 수 있다.
- 버그 제보가 오면 관리자가 **재현할 수 있을 만큼** 앱 상태를 본다 (버전·기기·설정 요약·화면 이동·API 호출·로그·JS 오류).
- 제보의 요청 id 로 서버 로그를 바로 찾는다 (`X-Request-Id` > 서버 MDC).
- 개인정보·비밀값은 모으지 않거나 가린다. 기기 메모리는 상한 있는 링버퍼로만 쓴다.

## 하지 않는 것

- 계정·로그인 연결 (기기 단위 익명 설치 id 만).
- 관리자 답장 기능 (회신용 이메일로 관리자가 직접 메일).
- 전체 서버 접근 로그 (요청 id 필터는 실패·느린 요청만 한 줄 남김. 서버 로그 정리는 별도 작업).
- OTA 업데이트 정보 (앱에 expo-updates 가 없음 > `updateId` 는 비워 둠, 생기면 채움).

## 전체 흐름

```
앱 진단 수집기(링버퍼: 화면 이동 30, API 호출 50, 로그 200, JS 오류 10)
  ├ API 클라이언트: 모든 요청에 X-Request-Id, 호출 요약 기록
  ├ console.warn/error·전역 JS 오류 가로채기
  └ 화면 이동(pathname) 기록
의견 보내기 화면 (더보기 > 의견 보내기, 오류 화면 > 이 문제 알리기)
  > POST /api/v1/feedback (multipart: report JSON + images)
  > 실패 시 기기 보관함(최대 5건) > 앱 시작·앱 복귀 때 다시 보냄
서버: 검증 > 속도 제한 > 이미지 다시 인코딩(메타데이터 제거) > MinIO feedback/ > DB 저장
관리자: /admin/feedback 목록·상세·상태·메모·진단 JSON 내려받기, 대시보드 확인할 일 "새 제보 N건"
보관: 180일 지나면 제보·사진 삭제 (6시간 틱)
```

## 제보 종류: 서버 데이터

- 표 `feedback_category` (code, name, description, sort_order, is_enabled, is_bug_report, is_default).
- 처음 값 3개: `bug` 버그 제보(진단 기본 켬), `suggestion` 의견·제안, `other` 기타(기본값).
- 앱은 `GET /api/v1/feedback/categories` 로 받음. 못 받으면 종류 칸 없이 보내고 서버가 기본 종류로 저장.
- 관리자 화면에서 추가·이름 바꾸기·켜기/끄기·순서.

## 진단 정보 (schemaVersion 1)

| 묶음 | 모으는 것 | 빼거나 가리는 것 |
|---|---|---|
| app | 버전, 빌드 번호, 개발 빌드 여부, updateId(없으면 비움) | - |
| device | 플랫폼, OS 버전, 기기 모델·제조사, 실기기 여부, 화면 크기·배율 | 기기 이름, 시리얼, 광고 id |
| locale | 언어 태그, 시간대 | 위치 |
| accessibility | 글자 크기 배율, 다크 모드, 동작 줄이기, 화면 읽기 켬 | - |
| network | 연결 종류, 연결됨, 인터넷 닿음 | IP, SSID |
| notifications | 권한 상태, 켠 알림 종류 수, 관심 기술 수, 방해 금지 켬 여부, 받는 방식 | 푸시 토큰, 관심 기술 이름, 방해 금지 시각 |
| breadcrumbs (30) | 시각, 화면 경로(`/articles/1134`) | 쿼리 문자열 |
| apiCalls (50) | 시각, 메서드, 경로, 쿼리(안전한 값만), 상태, 소요 ms, 에러 코드, 요청 id | 검색어 원문(길이만), 토큰·키·이메일류 값, 요청·응답 본문 |
| logs (200) | 시각, 수준(warn·error·info), 문구 300자 | 문구 안 푸시 토큰·이메일·Bearer·긴 비밀값 모양 |
| jsErrors (10) | 시각, 이름, 문구, 스택 2000자, 앱 종료 여부 | 같은 가림 규칙 |

- 기본 켬. 끄면 진단 묶음을 보내지 않음 (앱 버전·플랫폼·OS 버전·에러 코드·화면은 분류용으로 늘 보냄, 화면에 안내).
- 보내기 전 "무엇이 가는지 보기"로 펼쳐 확인.
- 서버도 한 번 더 가림 (푸시 토큰·이메일·Bearer 모양), 크기 256KB 상한.

## 서버

- 모듈: 도메인 `SB-Domain-Member` `member.feedback` (엔티티·저장소), 유스케이스 `SB-Application` `application.feedback`, 진입점 `SB-Web`.
- 표 `feedback_report`, `feedback_image` (V0.13.0). 설치 id 는 SHA-256 으로만 저장.
- `POST /api/v1/feedback`: 글 1~2000자, 이메일 선택(254자), 사진 3장·장당 5MB·JPEG/PNG/WebP, 진단 256KB.
  - 속도 제한 (DB 기준, 두 컨테이너 공통): 기기당 1시간 5건·하루 20건, 전체 1시간 300건 > 429 `FEEDBACK_RATE_LIMITED`.
  - 사진은 긴 변 1600px JPEG 로 다시 인코딩 (EXIF 위치 정보 제거) > `feedback/{yyyy}/{MM}/{uuid}.jpg`.
  - 저장소가 없거나 실패하면 글은 저장하고 사진 수만 기록 (`dropped_image_count`).
- 기존 이미지 리사이저(`resizeToJpeg`)·저장소 `delete` 는 #130 과 같은 변경을 그대로 씀 (병합 충돌 방지).
- `RequestIdFilter`: 들어온 `X-Request-Id`(8~64자 영숫자·-) 또는 새 값 > MDC `requestId` > 응답 헤더. 4xx·5xx·3초 넘는 요청만 한 줄 로그. 로그 패턴 `logging.pattern.correlation`.
- 보관: `secbrief.feedback.retention-days: 180`, 6시간 틱.

## 관리자

- 메뉴 "사용자 > 의견·제보".
- 목록: 상태 탭(새로 옴·확인 중·고침·닫음·전체, 개수), 종류·플랫폼·앱 버전·에러 코드·요청 id 거르기, 쪽 넘김.
- 상세: 글, 사진(누르면 원본), 앱·기기 표, 설정 요약, 화면 이동 타임라인, API 호출 표(요청 id 복사), 로그, JS 오류, 같은 에러 코드·같은 앱 버전 제보, 상태·메모 바꾸기(감사 기록), 진단 JSON 내려받기.
- 대시보드 확인할 일: "새 제보 N건".

## 앱

- 새 패키지 (`npx expo install`, 네이티브 빌드 필요): `expo-image-picker`(갤러리), `expo-image-manipulator`(줄이기 1600px JPEG), `react-native-view-shot`(오류 화면 캡처), `expo-network`(연결 종류).
- 진단 링버퍼·가림 규칙은 `core/diagnostics` (아무 계층도 모름), 수집은 `data/sources/device-diagnostics-source.ts`, 화면은 `features/feedback`.
- 오류 화면(`SbErrorState`, `SbInlineErrorState`)은 디자인 시스템 안 신고 문맥(`SbErrorReportProvider`)이 있으면 "이 문제 알리기"를 보여 줌. 루트 레이아웃이 문맥을 줌 (화면 캡처 > 의견 보내기 화면, 에러 코드·화면 경로 첨부).
- 보내기 실패: 기기 보관함(최대 5건, 7일, 10번 시도) > 앱 시작·앱 복귀 때 다시 보냄. 사진 파일이 사라졌으면 글만 보냄.

## 검증

- 서버: 단위(검증·가림·속도 제한·진단 해석), 통합(Testcontainers: 보내기 > 관리자 목록·상세·상태·내려받기, 보관 삭제, 요청 id 헤더).
- 앱: 링버퍼 상한·문구 길이, 가림 규칙, 진단 묶음 크기, 보관함 재시도·폐기 규칙, 규칙 테스트.
- 실측: 로컬 서버 + MinIO + Expo 웹에서 1건 보내 관리자에서 확인, 요청 id 로 서버 로그 찾기, 상태 바꾸기.
