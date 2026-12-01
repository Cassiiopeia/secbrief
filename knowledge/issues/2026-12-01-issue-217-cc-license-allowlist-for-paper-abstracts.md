---
type: issue-knowledge
id: "issue-217"
title: "논문 초록 AI 요약 허용 라이선스는 CC0·CC BY·CC BY-SA 허용 목록뿐 (NC·ND 제외)"
created: 2026-12-01
topics: ["papers", "license", "creative-commons", "ai-summary", "crossref"]
status: active
related: ["[[issue-17]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/217"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.14.3"
build_number: 30
issue: 217
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/217"
feature: "spring"
commit_base: "d92391b394521279cbcaaf82f70a30bdd6ef7d35"
commit_head: "cb0de67fffbd2da8a1c024080f3aaa056963cff0"
commit_count: 1
merge_commit: "2250d0537e12f861d31ef279d5db75cc7babb78b"
changed_modules: ["server/SB-Domain-Advisory", "docs", "server/SB-Web"]
main_files: ["server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/constant/PaperAbstractUseTest.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/constant/PaperAbstractUse.java", "docs/superpowers/specs/2026-11-30-security-papers-design.md", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/paper/PaperCollectFlowTest.java"]
lines_added: 72
lines_deleted: 25
---

# 논문 초록 AI 요약 허용 라이선스는 CC0·CC BY·CC BY-SA 허용 목록뿐 (NC·ND 제외)

`PaperAbstractUse.CC_LICENSE_ONLY` 출처(Crossref 보안 학술지)는 초록 라이선스가 CC0·CC BY·CC BY-SA일 때만 초록을 보관해 AI 요약. 그 밖은 초록 버리고 제목·링크만.

## 배경
- 기존 판정이 라이선스 주소에 `creativecommons.org/licenses/by`가 들어 있는지만 봄 > `by-nc`, `by-nc-nd`, `by-nc-sa`, `by-nd`도 요약 허용
- 기존 테스트(`PaperAbstractUseTest`)가 `by-nc-nd`를 허용으로 고정하고 있었음

## 결정
- 차단 목록이 아니라 허용 목록 방식: CC0(`publicdomain/zero`), CC BY, CC BY-SA만 허용
- NC 제외 이유: 앱을 상업 서비스로 볼 수 있음
- ND 제외 이유: AI 요약은 원문을 바꿔 만든 2차 저작물(Adapted Material)로 볼 수 있어 변경 금지 조건에 걸림
- 판정은 `PaperAbstractUse` 한 곳의 정규식. 경로 뒤는 `/`·끝만 허용 > 버전·국가 접미사(`/by/4.0/`, `/by/3.0/us/`)와 `/legalcode` 인정, `byx`·다른 도메인 경로는 거부
- 한 논문에 라이선스가 여럿이면 첫 CC 주소만 봄 (덜 허용하는 쪽이라 유지)

## 동작 변화
- NC·ND·그 밖의 주소 초록은 요약 입력에서 제외
- 관리자 표시 이름 「CC BY·CC0 초록만 요약」 > 「CC0·CC BY·CC BY-SA 초록만 요약」
- 운영 데이터 영향 없음: Crossref 보안 학술지 195건 중 NC·ND 2건 모두 초록 없음, 요약된 NC·ND 논문 0건 > 정리할 데이터 없음

## 코드 위치
- `server/SB-Domain-Advisory/.../advisory/constant/PaperAbstractUse.java > isAbstractUsable()` (`SUMMARIZABLE_CREATIVE_COMMONS_URL`)
- `server/SB-Domain-Advisory/src/test/.../advisory/constant/PaperAbstractUseTest.java`
- `server/SB-Web/src/test/.../web/paper/PaperCollectFlowTest.java`
- 설계 문서 `docs/superpowers/specs/2026-11-30-security-papers-design.md` 라이선스별 판정 표

## 주의점
- 허용 라이선스를 늘릴 때는 이 허용 목록에만 추가. 포함 검사(`contains`)로 되돌리면 NC·ND가 다시 통과
- 이미 적용된 마이그레이션 `V0.18.5`의 옛 설명 주석은 고치지 않음 (적용된 파일 불변 규칙) > 주석 문구와 실제 판정이 다름

## 검증
- `PaperAbstractUseTest` 21건: 허용 8, 거부 10, 빈 값·null
- `PaperCollectFlowTest`: Crossref 출처 by-nc·by-nc-nd 논문 초록 버림 확인
- 관련 모듈 테스트 1,540건 실패 0
- v0.14.4 운영 배포(2026-12-01) 서버 정상

## 후속
- 없음

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/217
- https://github.com/Cassiiopeia/secbrief/pull/218
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/217#issuecomment-7296575966
