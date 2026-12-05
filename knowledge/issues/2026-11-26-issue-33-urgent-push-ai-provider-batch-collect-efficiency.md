---
type: issue-knowledge
id: "issue-33"
title: "긴급 소식 푸시 묶음 발송, AI 제공자 선택·제목 묶음 분석, 조건부·동시 수집 구조"
created: 2026-11-26
topics: ["push-alert", "ai-provider", "collect-efficiency", "importance", "deploy-migration"]
status: active
related: ["[[issue-17]]", "[[issue-40]]", "[[issue-44]]", "[[issue-10]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/33"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.5.0"
build_number: 12
issue: 33
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/33"
feature: "spring"
commit_base: "0d86bba7ed7717cda88dd6fae334d34c7bef8465"
commit_head: "cece2203cf8356b47d5ccc5c6a5bf1f2880259d3"
commit_count: 4
merge_commit: "bb64a44510624bc587d83277add02423522a09c6"
changed_modules: ["server/SB-Domain-Advisory", "mobile/src", "server/SB-Web", "server/SB-Application", "server/SB-Domain-Member", "mobile/tests", "mobile", ".github", "server/SB-Common", "site"]
main_files: ["server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/notification/UrgentAlertDispatchTest.java", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/search/ArticleSemanticSearchTest.java", "server/SB-Domain-Member/src/main/java/kr/suhsaechan/secbrief/member/push/ExpoPushSender.java", "server/SB-Application/src/test/java/kr/suhsaechan/secbrief/application/summary/ArticleSummaryProcessServiceTest.java", "server/SB-Domain-Member/src/test/java/kr/suhsaechan/secbrief/member/push/ExpoPushSenderTest.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/ai/ArticleTitleAnalysisPrompt.java", "mobile/src/features/today/today-briefing-content.tsx", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/advisory/ArticleKeywordQueryTest.java"]
lines_added: 21004
lines_deleted: 1140
api_endpoints: ["GET /api/v1/articles/{articleId}/image", "GET /api/v1/articles/{articleId}", "GET /api/v1/articles/search", "GET /api/v1/keywords/trending"]
db_migrations: ["V0.5.1__fix_articles_collected_during_deploy_switch.sql", "V0.5.0__add_push_device_and_feed_cache.sql"]
config_keys: ["application.yml:spring.jpa.properties.hibernate.default_batch_fetch_size", "application.yml:secbrief.ai.provider", "application.yml:secbrief.ai.ollama.base-url", "application.yml:secbrief.ai.ollama.model", "application.yml:secbrief.ai.ollama.api-key", "application.yml:secbrief.ai.request-batch-size", "application.yml:secbrief.summary.enabled", "application.yml:secbrief.summary.batch-size", "application.yml:secbrief.summary.tick-budget-seconds", "application.yml:secbrief.summary.daily-limit", "application.yml:secbrief.summary.tick-milliseconds", "application.yml:secbrief.summary.initial-delay-milliseconds"]
env_or_secret_names: ["EXPO_PUBLIC_EAS_PROJECT_ID", "IOS_PUSH_APS_ENVIRONMENT", "GOOGLE_SERVICES_JSON_PATH"]
---

# 긴급 소식 푸시 묶음 발송, AI 제공자 선택·제목 묶음 분석, 조건부·동시 수집 구조

긴급 소식은 기기마다 묶어 5분 틱에 1건으로 보내고, AI는 설정으로 제공자를 고르며 제목 여러 건을 한 번에 분석함. 수집은 조건부 요청·출처 동시 수집.

## 배경
- 알림 없음: 긴급 소식(KISA 긴급, KEV, CVSS 9.0 이상)도 앱을 열어야 확인
- AI가 Anthropic 한 곳 고정, 기사 1건당 호출 1번, 운영 키 없어 번역 0건 (2026-11-26 실측)
- 수집마다 피드 전체 다운로드, 기사별 중복 조회, 출처 순차 수집 (느린 NVD가 나머지를 막음)
- 작업 중 범위 확대: 출처 7곳 > 15곳, 중요도·키워드·요약·검색·이미지·앱 탭 재구성까지 포함 (v0.5.0, v0.5.1)

## 결정
- 사용자 지시("묻지 말고 전부 구현")로 승인 절차 없이 결정, 이유는 설계 문서에 기록
- 푸시 제공자 Expo: 서버가 FCM·APNs 인증서를 직접 다루지 않고 API 하나로 두 플랫폼 발송
- 기사별이 아닌 기기별 묶음 1건: NVD 고위험 건수가 많아 알림 폭주 방지
- 알림 종류 3개(`KISA_URGENT`, `KEV`, `CRITICAL_CVE`), 기사 1건은 종류 1개 (KEV > KISA > 그 밖)
- 번역 대기: AI 처리 완료 또는 수집 후 10분 지난 기사만 발송 (한국어 제목으로 알리기)
- 받을 기기 없으면 처리 완료 표시: 나중에 등록한 기기에 지난 소식 몰아 보내지 않기
- AI 제공자 `secbrief.ai.provider`(anthropic, ollama), 프롬프트·스키마·검증은 제공자 무관 공통 코드
- 중요도 규칙 하한(경보단계 상향 HEADLINE, KEV·KISA 긴급 NOTABLE 이상): AI 없거나 실패해도 큰 소식이 묻히지 않게
- 의미 검색 벡터는 `real[]` + 서버 계산: 공용 DB에 확장 설치 회피
- 버린 대안: KISA 공지사항 피드(사이트 점검 안내), MSRC 피드(3MB, 건수 과다)

## 동작 변화
- `PUT /api/v1/push-devices`: 푸시 토큰이 기기 식별값, 빈 종류 목록이면 기기 삭제
- 무효 토큰(`DeviceNotRegistered`)은 발송 응답·15분 뒤 접수증에서 확인 후 삭제
- 다른 Expo 프로젝트 토큰 때문에 요청이 통째로 거부되면 그 토큰만 걸러 지우고 재발송
- 고위험 CVE 알림은 AI가 ROUTINE으로 본 건 제외 (AI 판단 없으면 발송)
- 수집: ETag/Last-Modified 저장, 304는 성공, 검증값은 저장 완료 뒤에만 기록
- `Article`은 `@DynamicUpdate`로 바뀐 열만 UPDATE (수집·AI·알림·이미지가 서로 열을 덮지 않게)
- 요약 입력은 출처가 피드·공개 API로 준 글만, 입력에 없는 숫자가 나오면 폐기 (서비스 원칙 2)
- 앱 하단 탭: 홈, 소식, 취약점, 탐색, 더보기 / 기사는 앱 안 상세로 열기

## 코드 위치
- `server/SB-Application/.../notification/UrgentAlertDispatchService.java > dispatchPendingAlerts()`
- `server/SB-Domain-Member/.../member/push/ExpoPushSender.java > send()`
- `server/SB-Domain-Member/.../member/constant/AlertCategory.java > AlertCategory`
- `server/SB-Domain-Advisory/.../advisory/ai/ArticleTitleAnalysisPrompt.java > ArticleTitleAnalysisPrompt`
- `server/SB-Domain-Advisory/.../advisory/collector/FeedHttpClient.java > FeedHttpClient`
- `server/SB-Web/.../web/scheduler/ArticleCollectScheduler.java > ArticleCollectScheduler`
- `server/SB-Web/src/main/resources/db/migration > V0.5.0__add_push_device_and_feed_cache.sql`, `V0.5.1__fix_articles_collected_during_deploy_switch.sql`

## 주의점
- Blue-Green 전환 중 이전 버전 서버가 새 마이그레이션의 출처를 먼저 수집해 제목 HTML 문자 참조·긴급도 누락 발생 > `V0.5.1` 값 보정. 출처 추가 배포는 `is_enabled = false`로 넣고 배포 후 켜기
- 적용된 `V0.5.0`, `V0.5.1` 수정 금지 (기동 실패), 스키마 변경은 새 버전 파일로
- KISA 항목은 AI 요약 없음 (피드에 요약문 없음, 공지 본문 미수집)
- GitHub 권고 high는 1페이지(100건)만 읽어 첫 수집에서 일부 누락 가능
- 키·접속 정보 없으면 해당 기능(AI, 푸시, 이미지)만 건너뛰고 나머지는 동작

## 검증
- 서버 테스트 582건 통과, 앱 jest 182건 통과
- 운영 배포 후: 출처 15곳 등록, 새 API 응답, 키 등록 뒤 제목 분석 120건·번역 110건·요약 32건 처리, MinIO 이미지 20장, 의미 검색 `SEMANTIC` 응답
- 실기기 푸시 수신은 #44에서 확인

## 후속
- 푸시 운영 설정(Expo 프로젝트, FCM, APNs): #44
- AI 키 여러 개·우선순위·관리자 화면: #40
- 알림 누름 이동·방해 금지 시간: #70

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/33
- PR #34, #37 (develop), 릴리스 #35·#38, 배포 #36·#39
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/33#issuecomment-7181948488
- 배포 후 확인: https://github.com/Cassiiopeia/secbrief/issues/33#issuecomment-7182896531
- 설계: docs/superpowers/specs/2026-11-26-push-alerts-ai-providers-collect-efficiency-images-design.md
