---
type: issue-knowledge
id: "issue-149"
title: "앱 안 의견 보내기·버그 제보 계약: POST /api/v1/feedback, 진단 정보 가림, X-Request-Id 로그 연결, DB 기준 속도 제한, 180일 보관"
created: 2026-11-30
topics: ["feedback", "diagnostics", "request-id", "admin", "privacy"]
status: active
related: ["[[issue-150]]", "[[issue-172]]", "[[issue-10]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/149"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.11.0"
build_number: 24
issue: 149
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/149"
feature: "spring"
commit_base: "e78cc3f0b6317ef940137008622f35cb4958c259"
commit_head: "968af5b5301c162d5ca2ecdba845962bd849a475"
commit_count: 1
merge_commit: "5f5f328b5190f3546ee9d2355391d43dd5d263e9"
changed_modules: ["mobile/src", "server/SB-Application", "server/SB-Web", "server/SB-Domain-Member", "mobile/tests", "mobile", "server/SB-Common", "docs"]
main_files: ["server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/feedback/FeedbackFlowTest.java", "server/SB-Web/src/main/resources/templates/admin/feedback-detail.html", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/feedback/admin/FeedbackDiagnosticsView.java", "mobile/src/features/feedback/feedback-screen.tsx", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/feedback/FeedbackSubmissionPolicy.java", "server/SB-Web/src/main/java/kr/suhsaechan/secbrief/web/admin/controller/AdminFeedbackController.java", "server/SB-Domain-Member/src/main/java/kr/suhsaechan/secbrief/member/feedback/FeedbackReport.java", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/feedback/admin/AdminFeedbackService.java"]
lines_added: 5216
lines_deleted: 28
api_endpoints: ["POST /api/v1/feedback", "GET /api/v1/feedback/categories"]
db_migrations: ["V0.13.0__add_feedback_report.sql"]
config_keys: ["application.yml:spring.servlet.multipart.resolve-lazily", "application.yml:logging.pattern.correlation", "application.yml:secbrief.feedback.retention-enabled", "application.yml:secbrief.feedback.retention-days", "application.yml:secbrief.feedback.retention-tick-milliseconds", "application.yml:secbrief.feedback.retention-initial-delay-milliseconds", "application.yml:secbrief.feedback.per-device-hourly-limit", "application.yml:secbrief.feedback.per-device-daily-limit", "application.yml:secbrief.feedback.global-hourly-limit", "application.yml:secbrief.feedback.image-long-side-pixels", "application-test.yml:secbrief.feedback.retention-enabled"]
---

# 앱 안 의견 보내기·버그 제보 계약: POST /api/v1/feedback, 진단 정보 가림, X-Request-Id 로그 연결, DB 기준 속도 제한, 180일 보관

앱 제보는 사진 3장·진단 정보·요청 id를 붙여 서버로 보내고, 관리자는 `/admin/feedback`에서 처리. 진단의 실패 호출 요청 id로 서버 로그를 바로 찾음.

## 배경
- 더보기 "문의"는 메일·지원 페이지뿐, 앱 안 제보 수단 없음
- 버그 제보에 앱 버전·기기·직전 화면·실패 요청이 없어 재현 어려움, 오류 화면 에러 코드를 알릴 길 없음

## 결정
- 제보 종류는 서버 데이터(`feedback_category`, 처음 값 `bug`·`suggestion`·`other`). 못 받으면 종류 없이 보내고 서버가 기본 종류로 저장
- 계정 연결 없이 기기 단위 익명 설치 id만, SHA-256 해시로 저장
- 진단은 기기에서 먼저 가림 + 서버에서 한 번 더 (푸시 토큰·이메일·Bearer·긴 비밀값 모양). 검색어는 원문 대신 길이만
- 사진은 받은 파일 그대로 두지 않고 긴 변 1600px JPEG로 다시 인코딩 > EXIF 위치 등 메타데이터 제거
- 속도 제한 DB 기준: Blue-Green 두 컨테이너·재시작에도 같은 값 (메모리 기준이면 컨테이너마다 따로 셈)
- 하지 않는 것: 관리자 답장 기능(회신 이메일로 직접), 전체 접근 로그, OTA 정보(`updateId` 비움)
- 보관 180일 후 제보·사진 삭제 (6시간 틱)

## 동작 변화
- 새 API: `POST /api/v1/feedback`(multipart), `GET /api/v1/feedback/categories`. 새 표 `feedback_report`·`feedback_image`·`feedback_category` (V0.13.0)
- 검증: 글 1~2000자, 사진 3장·장당 5MB·JPEG/PNG/WebP, 진단 256KB
- 속도 제한: 기기당 1시간 5건·하루 20건, 전체 1시간 300건 > 429 `FEEDBACK_RATE_LIMITED`
- 사진 하나라도 못 읽으면 저장 전 거부. 저장소 실패 시 그 사진만 빠지고 글은 저장(`dropped_image_count`)
- 앱 모든 요청에 `X-Request-Id`. 서버 `RequestIdFilter`가 `[A-Za-z0-9-]{8,64}`면 그대로, 아니면 새 UUID
- 앱 실패 보관함: 최대 5건·7일. 연결·시간 초과·5xx·속도 제한만 재전송, 입력 거부 4xx는 버림. 3번 실패하면 사진 빼고 보냄
- 오류 화면 "이 문제 알리기" > 에러 코드·화면 자동 첨부 (화면 캡처는 iOS·Android만, 웹 없음)
- 관리자: 목록·상세·상태·메모(관리자 기록)·진단 JSON 내려받기, 대시보드 "새 제보 N건"

## 코드 위치
- `server/SB-Web/.../web/controller/FeedbackController.java > FeedbackController`
- `server/SB-Application/.../application/feedback/FeedbackSubmissionPolicy.java > FeedbackSubmissionPolicy`
- `server/SB-Application/.../application/feedback/FeedbackImageProcessor.java > FeedbackImageProcessor`
- `server/SB-Application/.../application/feedback/FeedbackSensitiveTextMasker.java > FeedbackSensitiveTextMasker`
- `server/SB-Application/.../application/feedback/admin/AdminFeedbackService.java > AdminFeedbackService`
- `mobile/src/core/diagnostics/diagnostic-text-masking.ts`, `mobile/src/features/feedback/feedback-outbox-rules.ts`, `mobile/src/data/sources/secbrief-api-client.ts`

## 주의점
- 사진 5MB 제한은 `FeedbackSubmissionPolicy` 상수와 `spring.servlet.multipart.*` 상한을 함께 맞춤. `resolve-lazily: true`라 상한 초과도 표준 에러 응답(413 `FEEDBACK_UPLOAD_TOO_LARGE`)으로 감
- 진단 가림 규칙은 앱(`diagnostic-text-masking.ts`)·서버(`FeedbackSensitiveTextMasker`) 두 곳. 대상 늘릴 때 양쪽 함께
- 요청 id로 찾을 수 있는 서버 로그는 실패(4xx·5xx)·3초 넘는 요청뿐
- 사진 다시 인코딩은 공용 `ArticleImageResizer`를 써 #172 동시 2장 상한을 함께 받음
- 요청 id 필터는 #150에서 로그 설정과 합쳐짐 (`logging.pattern.correlation` 제거, `RequestIdFormat`·`LogMdcKeys`)
- 새 네이티브 패키지(`expo-image-picker`, `expo-image-manipulator`, `react-native-view-shot`, `expo-network`) > 네이티브 빌드 필요

## 검증
- 서버 `FeedbackFlowTest`(통합)·`FeedbackSubmissionPolicyTest`·`RequestIdFilterTest`, 앱 진단 가림·상한·보관함 규칙 테스트
- 로컬 QA: 6MB 사진 400 `FEEDBACK_IMAGE_TOO_LARGE`, 21MB 요청 413, 진단 요청 id > 서버 로그 줄 찾기, 상태 변경 관리자 기록
- v0.12.0 운영 배포(2026-11-30), `/api/v1/feedback/categories` 200

## 후속
- QA 중 화면 버그 2개 #162로 등록·수정

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/149
- https://github.com/Cassiiopeia/secbrief/pull/169
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/149#issuecomment-7273996690
- QA: https://github.com/Cassiiopeia/secbrief/issues/149#issuecomment-7256711283
- 설계: `docs/superpowers/specs/2026-11-29-in-app-feedback-design.md`
