---
type: issue-knowledge
id: "issue-17"
title: "공개 출처 7곳 서버 수집, 제목 AI 분류·번역(원문 없는 숫자면 폐기), 앱 실데이터 표시로 Play 뉴스 정책 대응"
created: 2026-12-01
topics: ["source-collect", "ai-translation", "play-news-policy", "article-api", "data-model"]
status: active
related: ["[[issue-10]]", "[[issue-33]]", "[[issue-144]]", "[[issue-123]]", "[[issue-160]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/17"
capture_mode: "manual"
captured_at: "2026-12-01T20:41:18+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.3.0"
build_number: 8
issue: 17
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/17"
feature: "spring"
commit_base: "0d6fa381a462a305177a2ee949b0543e0c6ebd90"
commit_head: "dcc44e2e6ba1157e13dbfe77b8417f5a427e0ec7"
commit_count: 29
merge_commit: "f07270e8518789481d491a09a0f5756d30fb4652"
changed_modules: ["server/SB-Domain-Advisory", "mobile/src", "server/SB-Web", "mobile/tests", "server/SB-Application", ".github", "(root)", "docs", "mobile", "server"]
main_files: ["docs/superpowers/plans/2026-11-23-real-content-for-play-resubmission.md", "server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/policy/ArticleNormalizerTest.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/entity/Article.java", "server/SB-Application/src/test/java/kr/suhsaechan/secbrief/application/collect/ArticleCollectServiceTest.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/collector/NvdResponseParser.java", "mobile/src/data/mappers/api-response-mapper.ts", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/advisory/TodayAndTrendQueryServiceTest.java", "server/SB-Domain-Advisory/src/test/resources/fixtures/nvd/nvd-cves-page.json"]
lines_added: 9551
lines_deleted: 298
api_endpoints: ["GET /api/v1/today", "GET /api/v1/articles", "GET /api/v1/trends/weekly", "GET /api/v1/sources"]
db_migrations: ["V0.3.0__create_source_article_collect_run.sql"]
config_keys: ["application.yml:secbrief.ai.enabled", "application.yml:secbrief.ai.anthropic-api-key", "application.yml:secbrief.ai.model", "application.yml:secbrief.ai.batch-size", "application.yml:secbrief.ai.tick-milliseconds", "application.yml:secbrief.ai.initial-delay-milliseconds", "application.yml:secbrief.collect.enabled", "application.yml:secbrief.collect.tick-milliseconds", "application.yml:secbrief.collect.initial-delay-milliseconds", "application-test.yml:secbrief.collect.enabled", "application-test.yml:secbrief.ai.enabled", "application-test.yml:secbrief.ai.anthropic-api-key"]
env_or_secret_names: ["PRODUCTION_API_BASE_URL", "AI_TRANSLATION_NOTICE_LABEL", "HTTP_ERROR_CODE_PREFIX", "ANTHROPIC_API_KEY", "AI_ENABLED", "COLLECT_ENABLED"]
---

# 공개 출처 7곳 서버 수집, 제목 AI 분류·번역(원문 없는 숫자면 폐기), 앱 실데이터 표시로 Play 뉴스 정책 대응

서버가 공개 보안 출처를 주기 수집해 `source`·`article`·`collect_run`에 쌓고, 앱 5개 탭은 이 데이터만 보여 줌. 샘플 데이터는 운영 빌드에서 금지.

## 배경
- Play가 비공개 테스트(버전 코드 8)를 뉴스 및 잡지 정책 위반으로 거부: 정적 샘플 콘텐츠, 빈 뉴스 섹션, 게시일·출처 미표시, 앱 내 문의 없음.
- 실데이터 수집·표시로 바꿔 v0.4.0(버전 코드 9)으로 재제출.

## 결정
- 수집 위치: Spring 서버 안 스케줄러. 기존 배포 하나로 끝남. 버린 대안: 별도 Python 수집기(배포·언어 증가, 스키마 이중 관리), 외부 RSS 모음 서비스("우리 서버만 통신"·"공개 출처만" 원칙 충돌).
- 출처 범위: 공인 출처(근거) + 보안 매체(맥락) 둘 다 (사용자 결정). 1차 7곳: KISA 보호나라, CISA KEV, NVD(CVSS 9.0 이상), 데일리시큐, The Hacker News, BleepingComputer, GHSA. 보류: 보안뉴스·개인정보위(주소 이동).
- 출처는 코드가 아니라 `source` 테이블 행. 켜고 끄기는 `is_enabled`.
- 본문 미저장: 제목·원문 링크·게시자·게시일만 (기사 본문 전재 금지 원칙).
- AI는 제목 분류(주제 8종)와 해외 제목 한국어 번역만. 본문 요약·영향 버전 정리는 범위 밖. 모델은 당시 Claude Haiku 5.5, 공식 Anthropic Java SDK, 구조화 출력(JSON).
- 번역 검증: 원문에 없는 숫자열이 생기거나, 국내 항목·빈 값·원문과 같으면 번역 버림. 버전 숫자를 만들지 않는다는 원칙의 코드 장치.
- 같은 CVE(NVD·KEV)는 `cve_id`로 한 행 병합. 원문 링크·게시자는 NVD 유지, KEV 등재 시 `is_kev`만 갱신. 그 밖은 원문 URL로 중복 제거.
- 긴급 판정: CVSS 9.0 이상, KEV 등재, KISA 제목에 '긴급'. 오늘 탭 긴급 유지 72시간(주말 공백 방지).
- CVSS: NVD 기본 점수 v3.1 우선, 없으면 v4.0, 버전도 저장.
- 오늘·이번 주 기준: Asia/Seoul, `published_at`, 월요일 시작. 게시일 없으면 수집 시각 + `is_published_at_estimated`.
- 오늘 탭 읽은 현황·연속 일수 제거: 회원 기능이 없어 실제 값이 없음(지어낸 값 금지).

## 동작 변화
- 읽기 API 4개(인증 없음): `/api/v1/today`, `/articles`(커서 페이징, 잘못된 커서는 INVALID_CURSOR), `/trends/weekly`, `/sources`.
- 수집 스케줄러 1분 틱(출처별 주기 판정), AI 스케줄러 5분 틱. AI 3회 실패 시 `ai_status` FAILED, 화면은 원문 제목으로 표시.
- 앱: 모든 항목에 게시자·게시일(절대+상대)·원문 링크(인앱 브라우저), 해외 제목은 'AI 번역' 표시. 설정 탭에 문의·약관·출처 마지막 갱신·앱 버전.
- 오류 화면은 에러 코드 표시 (예: 오프라인 `APP_NETWORK`).

## 코드 위치
- `server/SB-Application/.../collect/ArticleCollectService.java > ArticleCollectService.collectDueSources()`
- `server/SB-Domain-Advisory/.../service/ArticleSaveService.java > ArticleSaveService.saveOrMerge()`
- `server/SB-Domain-Advisory/.../policy/ArticleUrgencyPolicy.java > ArticleUrgencyPolicy.isUrgent()`
- `server/SB-Domain-Advisory/.../ai/ArticleTitleAnalysisPolicy.java > ArticleTitleAnalysisPolicy.toAcceptedTranslation()`
- `server/SB-Application/.../ai/ArticleAiProcessService.java > ArticleAiProcessService.processPendingArticles()`
- `server/SB-Domain-Advisory/.../collector/NvdRequestThrottle.java > NvdRequestThrottle`
- `server/SB-Web/src/main/resources/db/migration/V0.3.0__create_source_article_collect_run.sql`
- `mobile/src/data/sources/secbrief-api-client.ts`, `mobile/tests/architecture/architecture-rules.test.ts`

## 주의점
- 출처 이용 조건: NVD 키 없이 30초당 5회(요청 간격 6초), GitHub API 인증 없이 시간당 60회.
- 출처 호출 주소는 URI로 넘김(문자열이면 이중 인코딩). 읽기 제한 시간은 본문 수신 중에도 적용되는 요청 팩토리 필요.
- AI 키(`ANTHROPIC_API_KEY`) 없으면 분류·번역이 비고 동향 탭이 의미 없음. 그동안 설정 탭 "AI가 번역해요" 문구는 사실과 다름.
- DB 테스트 컨테이너는 JVM 전체 1개 공유(클래스별 생성 시 두 번째 클래스부터 접속 끊김).
- Android 하단 탭바 0 높이: `SbPressable` 안쪽 `flex: 1` 원인, `flexGrow: 1`로 수정. 높이 미정 부모 안에서 `flex: 1` 금지.
- 앱 빌드 워크플로 3개의 `EXPO_PUBLIC_API_BASE_URL`은 운영 주소와 일치해야 함(규칙 테스트로 고정).

## 검증
- 운영 첫 수집 7곳 모두 SUCCESS, 2026-12-01 운영 실측 4개 API 200, 출처 29곳으로 확장됨.
- 에뮬레이터 라이트·다크·오프라인·원문 열기·메일 문의 확인.

## 후속
- AI 제공자 선택·묶음 처리: [[issue-33]]. 분류 체계 후속: [[issue-144]]. Play 프로덕션 신청은 #59.
- 남은 정리: 미사용 `expo-device`, `SbTabPageScaffold`, 접속 로그 보관 기간의 개인정보처리방침 반영.

## 링크
- 이슈 https://github.com/Cassiiopeia/secbrief/issues/17
- PR #18, 릴리스 PR #19, 승격 PR #20
- 보고서 https://github.com/Cassiiopeia/secbrief/issues/17#issuecomment-7100890338
- 완료 실측 https://github.com/Cassiiopeia/secbrief/issues/17#issuecomment-7296630882
- 설계 `docs/superpowers/specs/2026-11-23-real-content-for-play-resubmission-design.md`
