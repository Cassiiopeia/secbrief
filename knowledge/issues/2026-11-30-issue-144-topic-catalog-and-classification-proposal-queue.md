---
type: issue-knowledge
id: "issue-144"
title: "기사 주제는 catalog_topic 서버 데이터, AI 새 분류는 자동 생성 없이 후보 큐(catalog_proposal)로"
created: 2026-11-30
topics: ["article-classification", "catalog", "ai-prompt", "admin", "blue-green"]
status: active
related: ["[[issue-17]]", "[[issue-160]]", "[[issue-10]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/144"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:07+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.11.0"
build_number: 24
issue: 144
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/144"
feature: "spring"
commit_base: "a6ab283b85d0d20acaf639f580ca26969fe1543b"
commit_head: "74fa349c0491d8fb85686201a8ef4fa852e20d57"
commit_count: 3
merge_commit: "e78cc3f0b6317ef940137008622f35cb4958c259"
changed_modules: ["server/SB-Web", "server/SB-Application", "mobile/src", "server/SB-Domain-Advisory", "mobile/tests", "server/SB-Domain-Member", "(root)", ".github", "mobile", "server"]
main_files: ["server/SB-Web/src/main/resources/templates/admin/classification.html", "server/SB-Web/src/main/java/kr/suhsaechan/secbrief/web/admin/controller/AdminClassificationController.java", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/admin/classification/AdminClassificationQueryRepository.java"]
lines_added: 15472
lines_deleted: 1367
db_migrations: ["V0.11.0__add_topic_catalog_and_tag_proposal.sql"]
---

# 기사 주제는 catalog_topic 서버 데이터, AI 새 분류는 자동 생성 없이 후보 큐(catalog_proposal)로

주제는 enum이 아니라 서버 표 `catalog_topic`이 단일 원본. AI가 목록 밖 이름을 내면 후보 큐에 쌓고 관리자가 승인·합치기·무시.

## 배경
- 주제 9종이 `ArticleTopic` enum에 고정 → 새 주제 추가에 배포 필요
- AI가 목록 밖 분류를 내면 조용히 `GENERAL`/`other`로 버려져 부족한 분류를 알 수 없었음
- 관리자 화면에 분포·미분류율·재분류 수단 없음

## 결정
- 주제를 `catalog_tag`(kind TOPIC 행)가 아니라 별도 표 `catalog_topic`으로 분리. 이유: Blue-Green 전환 중 이전 버전이 `catalog_tag`를 `@Enumerated`로 읽어, 모르는 kind 행이 생기면 분류·관심 알림·카탈로그 API가 전부 실패. API 응답에서만 kind `TOPIC`으로 합쳐 내림
- 데이터 이전 없음: `article.topic` 열·API 값(`VULNERABILITY` 등) 그대로
- 코드가 동작을 거는 주제 4개만 상수(`ArticleTopicCode`): GENERAL(기본값, 숨김 불가), EVENT(행사 요약 형식), POLICY·PRIVACY(대응 모아보기 제외)
- 후보 자동 생성 안 함: 근거 기사 3건 이상이면 "추천"으로 위에 띄우기만, 이름·code·앱 노출은 사람이 정함
- 새 AI 호출 없음: `newTopic`·`newField`를 같은 제목 분석 응답에서 받음(건당 출력 약 +24토큰). 제품 후보는 규칙(AI 0)
- 버린 대안: 주제를 낱말 규칙으로 정하기(주제는 기사 성격이라 AI 판단 유지), 후보 자동 승인, 프롬프트 캐시(지시문 약 2천 토큰이라 최소 캐시 길이 미달 가능성 + 목록이 자주 바뀜)

## 동작 변화
- AI 결과 기록: 카탈로그에 있는 code > 그 주제 / 없음·GENERAL + 새 이름 > 정규화 이름이 기존 code·이름·별칭과 같으면 그 항목, 다르면 후보 큐
- 이름 정규화: 소문자, 공백·`·`·`-`·`_`·`.` 제거 (`악성 코드` = `악성코드`)
- 대기 후보 이름(종류별 상위 10개)을 AI 지시문에 실어 같은 뜻을 다른 말로 쪼개지 않게 함
- 후보 상태 PENDING / APPROVED / MERGED / IGNORED. IGNORED 이름은 다시 나와도 대기로 안 올라감
- 승인·합치기 > 근거 기사 재분류(주제는 바로, 분야·제품은 분류 틱 규칙)
- 관리자 `/admin/classification`(메뉴 수집 > 분류 현황): 숫자·분포·후보 처리·주제 편집·일반 주제 AI 다시 판단(최근 30일, 최대 300건, 하루 예산 가드)·전체 규칙 다시 분류
- 앱: 주제 이름·순서를 `GET /api/v1/catalog/tags` kind TOPIC에서 받음. 서버 code <-> 앱 값은 규칙 변환 한 곳(`REMOTE_ACCESS` <-> `remoteAccess`)

## 코드 위치
- `server/SB-Domain-Advisory/.../advisory/constant/ArticleTopicCode.java > ArticleTopicCode`
- `server/SB-Domain-Advisory/.../advisory/catalog/TagCatalogProvider.java > TagCatalogProvider`
- `server/SB-Domain-Advisory/.../advisory/catalog/CatalogNameNormalizer.java > CatalogNameNormalizer`
- `server/SB-Domain-Advisory/.../advisory/catalog/proposal/CatalogNameResolver.java > CatalogNameResolver`
- `server/SB-Domain-Advisory/.../advisory/catalog/proposal/CatalogProposalRecorder.java > CatalogProposalRecorder.record()`
- `server/SB-Domain-Advisory/.../advisory/ai/ArticleTitleAnalysisPrompt.java > ArticleTitleAnalysisPrompt.toSystemInstruction()`
- `server/SB-Application/.../application/ai/ArticleAiResultRecorder.java > ArticleAiResultRecorder`
- `server/SB-Application/.../application/admin/classification/AdminClassificationService.java > AdminClassificationService.requestGeneralTopicReanalysis()`
- `server/SB-Application/.../application/admin/catalog/AdminCatalogTopicService.java > AdminCatalogTopicService`
- `mobile/src/features/catalog/topic-catalog.ts`
- `mobile/tests/architecture/architecture-rules.test.ts`

## 주의점
- EVENT·POLICY·PRIVACY code를 바꾸면 행사 요약 형식·대응 모아보기 제외가 깨짐
- 앱 화면·기능 코드에 주제 이름 표·주제 code 배열을 쓰면 아키텍처 규칙 테스트 실패 > 카탈로그 경유 필수
- 새 주제 커버 그림은 범위 밖 > 일반 그림으로 표시
- V0.11.0은 운영 적용됨 > 고치지 말고 새 버전 파일로
- 배포 뒤 관리자 1회 작업: "기존 기사에서 제품 후보 모으기", "일반 주제 AI 다시 판단" > 추천 후보부터 처리
- 분야 집계 기준 변경 시 `/admin/interests`와 함께 확인 (#160)

## 검증
- 운영자 QA(로컬 jar + 운영 공개 기사 800건): 제품 후보 175개(추천 19), 주제 승인 악성코드 > MALWARE 근거 4건 재분류·앱 API 즉시 노출, 제품 승인·합치기, 무시, 주제 숨기기 확인
- v0.12.0 배포(2026-11-30), 서버 health UP

## 후속
- 새 주제 커버 그림 자산 작업 (논의 기록상 별도)

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/144
- PR: https://github.com/Cassiiopeia/secbrief/pull/161
- QA: https://github.com/Cassiiopeia/secbrief/issues/144#issuecomment-7256574478
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/144#issuecomment-7273983547
- 설계: docs/superpowers/specs/2026-11-29-article-classification-design.md
