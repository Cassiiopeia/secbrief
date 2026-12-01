---
type: issue-knowledge
id: "issue-123"
title: "NVD·GHSA 번역 제목은 제품과 결함 종류만 45자 안팎, CVE 번호·경로·함수명 제외 (지시문으로만 다듬음)"
created: 2026-11-29
topics: ["ai-prompt", "article-title", "nvd", "notification-ui"]
status: active
related: ["[[issue-124]]", "[[issue-17]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/123"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:08+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.10.1"
build_number: 23
issue: 123
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/123"
feature: "spring"
commit_base: "932af2913df1745ae3d7708e840fe7fb1df4c390"
commit_head: "6e6bc5042eb5072c51acdf0bad1541d6840ff867"
commit_count: 2
merge_commit: "2739a8de96bd1c2e4d2e8baf7c99a3ab537258e7"
changed_modules: ["server/SB-Domain-Advisory", "mobile/src", "mobile", "mobile/tests", "server"]
main_files: ["mobile/src/features/notifications/alert-detail-content.tsx", "mobile/tests/features/response-guide-view.test.ts", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/ai/ArticleTitleAnalysisPrompt.java", "server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/ai/TranslatedTitleRepairPromptTest.java", "mobile/src/features/notifications/notification-detail-view.ts", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/ai/TranslatedTitleRepairPrompt.java", "mobile/CLAUDE.md", "server/CLAUDE.md"]
lines_added: 125
lines_deleted: 55
---

# NVD·GHSA 번역 제목은 제품과 결함 종류만 45자 안팎, CVE 번호·경로·함수명 제외 (지시문으로만 다듬음)

취약점 기록 번역 제목 규칙은 AI 지시문(제목 분석·고쳐 쓰기)에서 정함. 알림 상세는 대응 안내 자료가 없으면 카드를 숨김.

## 배경
- NVD 제목이 "D-Link R15 1.22 이하 버전에서 CVE-… 취약점 발견: /flu…"처럼 CVE 번호·경로 조각이 섞여 길게 잘림
- 알림 상세에서 기사마다 "아직 모인 대응 안내가 없어요" 카드가 붙어 화면 절반을 차지(정보 없는 소음)

## 결정
- CVE 번호는 배지·확인된 정보에 이미 보이므로 제목 규칙에서 뺌. 경로·함수명 조각 금지, 제품 + 결함 종류 45자 안팎
- 규칙은 지시문(`ArticleTitleAnalysisPrompt`, `TranslatedTitleRepairPrompt`)만 다듬음
- 버린 대안: 검증 단계에서 긴 제목을 버리기 > 버리면 영어 원문 제목으로 돌아가 더 나빠짐
- 원문 값 정확성(영향 버전 등)은 유지(서비스 원칙 2)

## 동작 변화
- 운영 제목 18건 시험: 평균 67자 > 28자 (예: "D-Link R15 1.22 이하 취약점")
- 알림 상세: 대응·공식 대응·모아보기 건수가 모두 0이면 대응 안내 카드 없이 기사 행만

## 코드 위치
- `server/SB-Domain-Advisory/.../advisory/ai/ArticleTitleAnalysisPrompt.java > ArticleTitleAnalysisPrompt.toSystemInstruction()`
- `server/SB-Domain-Advisory/.../advisory/ai/TranslatedTitleRepairPrompt.java > TranslatedTitleRepairPrompt.toUserMessage()`
- `mobile/src/features/notifications/notification-detail-view.ts > toAlertArticleEntryView()` (`hasResponseGuideCard`)
- `mobile/src/features/notifications/alert-detail-content.tsx > AlertDetailContent`

## 주의점
- 제목 길이를 코드 검증으로 강제하면 영어 원문 대체로 이어짐 > 규칙을 바꿀 때는 지시문과 고쳐 쓰기 지시문을 함께 수정

## 검증
- 운영 제목 18건 표본 확인, 서버 테스트·앱 테스트 432건 통과
- PR #132로 develop 병합, 다음 배포에 포함(보고서 기준)

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/123
- PR: https://github.com/Cassiiopeia/secbrief/pull/132 (#124와 함께)
- 구현 결과: https://github.com/Cassiiopeia/secbrief/issues/123#issuecomment-7255240391
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/123#issuecomment-7255322159
