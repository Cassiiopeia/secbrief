---
type: issue-knowledge
id: "issue-160"
title: "관리자 분야 분포·그 밖 비율·분류 근거 집계는 뉴스를 빼고 공지·취약점만 센다"
created: 2026-11-30
topics: ["admin", "article-classification", "metrics"]
status: active
related: ["[[issue-144]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/160"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:08+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.10.1"
build_number: 23
issue: 160
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/160"
feature: "spring"
commit_base: "4aff5f02821f2711a9d05a6eca2532d5a93a4226"
commit_head: "e83b4d8ce51353e9aaad28099cc2c6400e2f4b94"
commit_count: 1
merge_commit: "74fa349c0491d8fb85686201a8ef4fa852e20d57"
changed_modules: ["server/SB-Application", "server/SB-Web"]
main_files: ["server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/admin/AdminInterestFieldCountTest.java", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/admin/interest/AdminInterestQueryRepository.java"]
lines_added: 77
lines_deleted: 7
---

# 관리자 분야 분포·그 밖 비율·분류 근거 집계는 뉴스를 빼고 공지·취약점만 센다

`/admin/interests`의 분야 관련 숫자는 분야를 붙이는 기사(뉴스 밖)만 집계. 분류 대기 숫자는 뉴스 포함 유지.

## 배경
- 뉴스는 기술 분야를 쓰지 않아 분류하면 대부분 `other`(그 밖)
- 뉴스까지 세어 "그 밖 비율"이 부풀려짐 > 분류 낱말을 늘려야 하는 것처럼 잘못 읽힘
- 운영 최근 30일(읽기 전용 SELECT): 합친 값 약 20.7%, 뉴스 밖 8.8%, 뉴스만 65.7%
- #144 작업 중 분류 현황 화면과 겹침 정리하다 발견

## 결정
- 분야 분포 SQL과 분류 근거 SQL(제품·낱말·AI·없음 4개 집계)에 뉴스 제외 조건 추가
- 뉴스 판별은 문자열 리터럴 대신 `ArticleKind.NEWS.name()`을 파라미터로 넘김 > enum 이름 변경에 따라감
- "분류 대기"(`classified_at is null`)는 그대로: 뉴스도 분류 처리 대상
- 버린 대안: 논의 기록 없음

## 동작 변화
- 그 밖 비율: 로컬 QA 26% > 2%, 운영 최근 30일 약 20.7% > 8.8%
- 화면 설명 "분야를 정하는 기사 기준"과 숫자 일치

## 코드 위치
- `server/SB-Application/.../application/admin/interest/AdminInterestQueryRepository.java > AdminInterestQueryRepository`
- `server/SB-Web/src/test/.../web/admin/AdminInterestFieldCountTest.java > AdminInterestFieldCountTest`

## 주의점
- #144의 `/admin/classification`도 "뉴스 밖 분야 그 밖 비율"을 보여 줌 > 분야 집계 기준을 바꿀 때 두 화면이 모두 뉴스를 빼는지 함께 확인
- 뉴스에도 분야를 붙이도록 정책이 바뀌면 이 조건 재검토

## 검증
- DB 테스트: 뉴스(그 밖)·공지(os) 1건씩 > 분포 os만, 근거 "못 정함" 0
- 서버 전체 테스트는 #144 브랜치에서 함께 실행, v0.12.0 배포(2026-11-30)

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/160
- PR: https://github.com/Cassiiopeia/secbrief/pull/161 (#144와 함께 병합)
- 수정 내역: https://github.com/Cassiiopeia/secbrief/issues/160#issuecomment-7256574267
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/160#issuecomment-7273985395
