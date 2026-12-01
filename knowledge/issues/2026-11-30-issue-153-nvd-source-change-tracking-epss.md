---
type: issue-knowledge
id: "issue-153"
title: "NVD 수정 CVE 추적: 사실 값은 규칙 갱신, 브리핑은 설명 해시가 바뀔 때만 다시 쓰기, Rejected 철회, EPSS"
created: 2026-11-30
topics: ["nvd", "source-change-tracking", "ai-summary", "epss", "data-freshness"]
status: active
related: ["[[issue-17]]", "[[issue-33]]", "[[issue-10]]", "[[issue-149]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/153"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:08+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring", "react-native-expo"]
app_version: "0.11.0"
build_number: 24
issue: 153
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/153"
feature: "spring"
commit_base: "0dfbf11dbdab8dd67370d51646f052caf99ccacd"
commit_head: "424c42a65d1e4905a92da43dec08705653e5eea2"
commit_count: 3
merge_commit: "afb82735d8178816864655e8e0a891be4b753596"
changed_modules: ["server/SB-Domain-Advisory", "server/SB-Application", "server/SB-Web", "mobile/src", "mobile/tests", "docs", "mobile", "server", "server/SB-Common"]
main_files: ["server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/sourcechange/SourceChangeTrackingFlowTest.java", "docs/superpowers/specs/2026-11-29-source-change-tracking-design.md", "server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/change/NvdRecordChangePolicyTest.java", "server/SB-Web/src/main/resources/templates/admin/source-changes.html", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/sourcechange/NvdChangeTrackService.java", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/admin/sourcechange/AdminSourceChangeService.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/change/NvdRecordChangePolicy.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/collector/NvdResponseParser.java"]
lines_added: 3642
lines_deleted: 119
db_migrations: ["V0.14.0__add_source_change_tracking.sql"]
config_keys: ["application-test.yml:secbrief.source-change.enabled"]
---

# NVD 수정 CVE 추적: 사실 값은 규칙 갱신, 브리핑은 설명 해시가 바뀔 때만 다시 쓰기, Rejected 철회, EPSS

NVD 수정일 범위로 우리 CVE를 주기 대조. 사실 값은 AI 없이 갱신·이력, 브리핑은 원문 설명이 실제로 바뀐 기사만 하루 상한 안에서 다시 씀.

## 배경
- NVD 수집이 게시일 창(`pubStartDate`)뿐 > 받은 뒤 바뀐 CVE 미반영, 재수집해도 "기존 값 유지"
- 운영 실측(2026-11-29, NVD 기사 540건): 받은 뒤 수정 212건(39%), 사실 값 없음 448건(83%), 게시 뒤 9.0 이상이 돼 놓친 CVE 다수
- 브리핑 요약 입력이 NVD 설명 그대로라 설명 속 영향·조치 버전이 바뀌면 브리핑 버전이 틀린 값이 됨(서비스 원칙 2)

## 결정
- 사실 값(CVSS 점수·버전·벡터, 심각도, CWE, 영향 제품)은 규칙 비교로 갱신, AI 0회. NVD가 준 라벨만 교체, 다른 출처 라벨 유지
- 브리핑은 요약 입력 해시(공백·제어문자 정리 후 SHA-256)가 바뀐 기사만 다시 씀. 사실 값만 바뀐 건 다시 안 씀(요약 입력에 점수·CPE 없음 + 숫자 검증이 막음)
- 다시 쓰기는 마지막 변경 6시간 뒤 1회, 하루 20건(`SUMMARY_REFRESH_DAILY_LIMIT`, 새 기사 요약 상한과 별도, 새 기사 우선). 이유: NVD 수정이 하루 안에 몰리고 같은 날 여러 번 고쳐짐
- 기존 브리핑은 지우지 않고 대기 표시만(새 열 `summary_refresh_requested_at`). `summary_status`에 새 enum 값을 넣지 않음 > Blue-Green 전환 중 이전 서버가 못 읽음
- 점수가 9.0 아래로 내려가도 기사·긴급 표시 유지(알림 흔들림 방지)
- 새 알림 경로 없음: 사실 값·EPSS·설명 변경은 알리지 않음
- 버린 대안: SSVC(값이 자주 빠졌다 붙음, 문구 설계 필요), 참조 링크 저장, GHSA·KEV 값 갱신(표본 변화 거의 없음), EPSS 급등 알림(과다 알림), 사실 값 변경마다 AI 호출

## 동작 변화
- 추적 틱 2시간: 직전 성공 120일 안이면 수정일 범위, 아니면 게시일 범위 전체 대조. 직전 범위 끝 1시간 앞부터 겹쳐 읽음, 실패 시 범위 미전진
- 같은 수정은 `source_modified_at`으로 한 번만 반영
- Rejected: `withdrawn_at` 채움, 목록·검색·홈·알림에서 제외, 상세·공유 링크에서만 "철회됨"
- 게시 30일 안 + 9.0 이상 + 우리에게 없음 > 기존 수집 저장 경로로 새 기사(게시 3일 지난 건 알림 처리 표시로 시작)
- EPSS: FIRST API, 1시간마다 확인하되 직전 성공 12시간 안이면 건너뜀, 100건씩
- API: `ArticleResponse.sourceChangedAt`·`isWithdrawn`, 상세 `changes`(최근 10건, 첫 채우기 제외)·`isBriefRefreshPending`·`epss`
- 앱: 상세 바뀐 내용·다시 쓰는 중·철회·EPSS 줄, 목록 상태 배지 1개 우선순위 철회됨 > 악용 중 > 긴급 > 널리 씀 > 업데이트
- 관리자 `/admin/source-changes`, 브리핑 화면 재요약 대기 카드, 대시보드 추적 실패 신호

## 코드 위치
- `server/SB-Application/.../application/sourcechange/NvdChangeTrackService.java > NvdChangeTrackService.trackChanges()`
- `server/SB-Application/.../application/sourcechange/NvdRecordApplier.java > NvdRecordApplier`
- `server/SB-Domain-Advisory/.../advisory/change/NvdRecordChangePolicy.java > NvdRecordChangePolicy.plan()`
- `server/SB-Domain-Advisory/.../advisory/summary/SummaryInputHash.java > SummaryInputHash`
- `server/SB-Application/.../application/summary/ArticleSummaryProcessService.java > ArticleSummaryProcessService`
- `server/SB-Application/.../application/sourcechange/EpssRefreshService.java > EpssRefreshService`
- `server/SB-Web/.../web/scheduler/SourceChangeScheduler.java > SourceChangeScheduler`
- `server/SB-Domain-Advisory/.../advisory/service/ArticleSpecifications.java > ArticleSpecifications`
- `mobile/src/features/article-detail/article-source-change-view.ts`, `mobile/src/features/articles/article-badges.ts`

## 주의점
- 해시 없는 예전 행: 새 설명으로 만든 제목 <-> 저장된 제목 비교로 설명 변경 판정(예전 입력 재수집 불가)
- 사실 값 첫 채우기는 이력에 `is_backfill`로 남기고 화면·목록에서 제외(잡음 방지)
- EPSS는 FIRST가 하루 1회 갱신 > 간격 줄여도 요청만 늘어남
- 마이그레이션 번호: #149의 V0.13.0이 먼저 들어와 V0.14.0 사용(Flyway는 적용된 최신보다 낮은 새 버전 거부)
- 위험 신호가 있으면 목록 업데이트 배지는 빠짐(배지 1개 규칙)

## 검증
- 운영자 QA(운영 NVD 기사 540건 사본 + 실제 NVD·FIRST API): 첫 대조 읽음 7,676 > 바뀐 기사 12, 새 기사 39, CWE 첫 채우기 436, 재요약 대기 7·건너뜀 5, EPSS 569건
- 서버 test 1460건, 앱 tsc·lint, jest 644건 통과. v0.12.0 배포(2026-11-30), V0.14.0 적용은 DB에서 따로 확인 안 함

## 후속
- SSVC 표시, 패치 링크 표시, GHSA·KEV 값 갱신은 별도 이슈 후보

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/153
- PR: https://github.com/Cassiiopeia/secbrief/pull/177
- 실측: https://github.com/Cassiiopeia/secbrief/issues/153#issuecomment-7257078917
- QA: https://github.com/Cassiiopeia/secbrief/issues/153#issuecomment-7257224197
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/153#issuecomment-7273997366
- 설계: docs/superpowers/specs/2026-11-29-source-change-tracking-design.md
