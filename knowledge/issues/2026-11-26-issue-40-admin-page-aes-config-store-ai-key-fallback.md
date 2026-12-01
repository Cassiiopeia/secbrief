---
type: issue-knowledge
id: "issue-40"
title: "관리자 페이지, 설정·AI 키 AES-256-GCM 암호화 저장, 키 우선순위 fallback과 설정 읽기 순서"
created: 2026-11-26
topics: ["admin-page", "config-store", "aes-gcm", "ai-key-fallback", "secret-config"]
status: active
related: ["[[issue-33]]", "[[issue-78]]", "[[issue-10]]", "[[issue-25]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/40"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:49+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.5.1"
build_number: 13
issue: 40
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/40"
feature: "spring"
commit_base: "8a2b99c07708eb9547c05512bcbc925772c6c279"
commit_head: "d8f176adf1e72e6264c8bf66f876f209b80d6615"
commit_count: 3
merge_commit: "c055a945bfd658ea434950af413741e65b392080"
changed_modules: ["server/SB-Web", "server/SB-Domain-Advisory", "server/SB-Application", "server/SB-Common", "server/SB-Domain-Member", ".github", "docs", "mobile/src", "mobile/tests", "server"]
main_files: ["server/SB-Web/src/main/resources/static/admin/js/admin-charts.js", "server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/ai/key/AnthropicApiKeyServiceTest.java", "server/SB-Web/src/main/resources/static/admin/js/admin-ui.js", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/admin/AdminAiKeyPageTest.java", "server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/ai/AnthropicStructuredCompletionClientTest.java", "server/SB-Common/src/main/java/kr/suhsaechan/secbrief/common/config/SystemConfigService.java", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/admin/AdminSettingsPageTest.java", "server/SB-Web/src/main/resources/templates/admin/ai-keys.html"]
lines_added: 11925
lines_deleted: 181
api_endpoints: ["GET /admin/audit", "GET /admin/stats/api/collect", "GET /admin/stats/api/ai-usage", "GET /admin/stats/api/api-usage", "GET /admin/stats/api/push-devices"]
db_migrations: ["V0.6.0__admin_system_config_ai_call_log.sql"]
config_keys: ["application.yml:server.tomcat.use-relative-redirects", "application.yml:server.servlet.session.cookie.http-only", "application.yml:server.servlet.session.cookie.same-site", "application.yml:server.servlet.session.cookie.secure", "application.yml:secbrief.secret.master-key", "application.yml:secbrief.admin.accounts", "application.yml:secbrief.usage.flush-enabled", "application.yml:secbrief.usage.flush-tick-milliseconds", "application-test.yml:secbrief.secret.master-key", "application-test.yml:secbrief.usage.flush-enabled"]
env_or_secret_names: ["EXPO_PUBLIC_EAS_PROJECT_ID", "IOS_PUSH_APS_ENVIRONMENT", "ANTHROPIC_API_KEY", "ADMIN_SESSION_COOKIE_SECURE", "SECBRIEF_SECRET_MASTER_KEY"]
---

# 관리자 페이지, 설정·AI 키 AES-256-GCM 암호화 저장, 키 우선순위 fallback과 설정 읽기 순서

운영 설정은 DB > 운영 yml > enum 기본값 순서로 읽고, 비밀 설정은 마스터 키로 암호화해 DB에 저장. AI 키는 여러 개를 순서대로 쓰고 실패 키는 5분 쉼.

## 배경
- 운영 상태 확인에 서버 접속·로그·DB 직접 조회 필요
- AI 키 1개뿐: 막히면 AI 처리 정지, 교체에 재배포 필요
- 비밀 설정 경로 분산: Anthropic 키 별도 전달, Expo 프로젝트 ID는 레포 변수
- AI 처리가 오래된 기사부터라 새 소식 요약·번역이 몇 시간 지연

## 결정
- elum·passQL 관리자 구조를 참고해 이식
- 화면: Thymeleaf + DaisyUI 5 + Chart.js, 전부 로컬 파일 (외부 CDN 비의존)
- 보안 체인 2개: 관리자(`/admin/**`, 세션 폼 로그인, CSRF) / 공개 API(`/api/**`, 세션 없음), 그 밖 경로 403
- 초기 관리자 계정은 운영 설정 `secbrief.admin.accounts[]`에서 기동 시 생성 (레포에 계정 정보 두지 않기)
- `ConfigKey` enum이 설정의 단일 원본 (묶음, 값 종류, 범위, 기본값), 30초 캐시
- 암호화 형식 `enc:v1:` + Base64(nonce 12바이트, 암호문, tag), AAD = 설정 키 이름 (다른 행으로 옮긴 암호문은 복호화 실패)
- 마스터 키 없으면 서버는 기동, 비밀 설정 저장만 거부
- 다음 키로 넘기는 오류: 401·402·403·429·529, 5xx, 연결 실패·시간 초과, 400 + credit balance
- 이용 추이는 개인 식별값 없이 화면 묶음별 일 건수만 (요청 경로는 메모리 카운터, 1분마다 저장)
- 비밀값 한 곳 원칙: 서버는 `application-prod.yml`(Secret `APPLICATION_PROD_YML`), 앱은 `.env`(Secret `ENV_FILE`)
- 하지 않은 것: 조회 전용 권한 단계, 서버 간 잠금·쿨다운 공유, 관리자 HTML 오류 페이지

## 동작 변화
- `/admin` 화면 8개: 로그인, 대시보드(추이 4종), 출처 관리, 설정, AI 키, AI 호출, 관리자 기록, 비밀번호 변경
- 로그인 아이디 기준 5회 실패 시 15분 잠금
- 호출마다 `ai_call_log` 기록 (입력 글·키 값은 남기지 않음), 일일 예산 초과 시 해당 틱 건너뜀
- 제목 분석 대기열을 최신 소식부터 처리
- 테스트 APK 워크플로가 `deploy` 푸시에서도 실행되어 Firebase App Distribution 자동 업로드

## 코드 위치
- `server/SB-Common/.../common/crypto/SecretCipher.java > encrypt()`, `decrypt()`
- `server/SB-Common/.../common/config/SystemConfigService.java > getSecret()`, `update()`
- `server/SB-Common/.../common/config/ConfigKey.java > ConfigKey`
- `server/SB-Domain-Advisory/.../advisory/ai/key/ApiKeyFallbackExecutor.java > execute()`
- `server/SB-Domain-Advisory/.../advisory/ai/key/ApiKeyHealthTracker.java > isCoolingDown()`
- `server/SB-Application/.../application/ai/AiDailyBudgetGuard.java > isBudgetExhausted()`
- `server/SB-Web/.../web/config/SecurityConfig.java > SecurityConfig`
- `server/SB-Web/.../web/admin/security/AdminLoginAttemptLimiter.java > recordFailure()`
- 키 서비스는 이후 #48에서 제공자 공통(`AiApiKeyService`, `AiApiKeyServiceRegistry`)으로 확장

## 주의점
- 마스터 키 `secbrief.secret.master-key` 변경·누락 시 DB 암호문 판독 불가 > 관리자 화면에서 키 재입력
- 운영 설정 파일은 Secret 원본, NAS 사본, 로컬 gitignore 사본 3곳을 함께 맞추기
- 이미 있는 관리자 아이디는 운영 설정 비밀번호를 바꿔도 반영 안 됨 > 화면의 비밀번호 변경 사용
- 로그인 잠금·키 쿨다운은 메모리: 재시작 시 초기화, Blue-Green 전환 중 두 컨테이너가 따로 셈
- 관리자 화면의 404·예상 못 한 오류는 JSON 응답
- 적용된 `V0.6.0` 수정 금지
- 레포 Secret `ANTHROPIC_API_KEY`는 서버에서 더 쓰지 않음 (PR 요약 워크플로만 참조)

## 검증
- 서버 테스트 855건, 앱 jest 182건 통과
- 로컬: v0.5.1 스키마에서 업그레이드, CSRF 없는 POST 거부, 실제 키가 `enc:v1:`로 저장되고 화면엔 끝 4자만
- 운영(v0.6.0): 세션 쿠키 `Secure; HttpOnly; SameSite=Lax`, AI 호출 100건 성공, 출처 15곳 수집 성공
- 확인 못 함: 실제 401·429·크레딧 부족 상황의 fallback (가짜 SDK로만 확인)

## 후속
- 설정 저장소 테스트 간헐 실패: #78
- OpenAI·Google 제공자와 플랫폼별 키: #48

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/40
- PR #41 (develop), 릴리스 #42, 배포 #43
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/40#issuecomment-7182893553
- 배포 후 확인: https://github.com/Cassiiopeia/secbrief/issues/40#issuecomment-7183598407
- 설계: docs/superpowers/specs/2026-11-26-admin-page-config-store-design.md
