---
type: issue-knowledge
id: "issue-172"
title: "이미지 줄이기 OOM 근본 원인: 건너뛰며 읽기 간격 내림 계산과 동시 상한 없음 (ceilDiv·동시 2장)"
created: 2026-11-30
topics: ["image-resize", "oom", "memory", "jvm"]
status: active
related: ["[[issue-150]]", "[[issue-149]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/172"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:43+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.11.0"
build_number: 24
issue: 172
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/172"
feature: "spring"
commit_base: "be031f7efbe2ecfe614afb04c60634c308e0773c"
commit_head: "eba46fa010a356b706c99d86ab3c7878456635b3"
commit_count: 1
merge_commit: "577528347220b15a14bbc7d68d59e6e9ad239d15"
changed_modules: ["server/SB-Domain-Advisory"]
main_files: ["server/SB-Domain-Advisory/src/test/java/kr/suhsaechan/secbrief/advisory/image/ArticleImageResizerTest.java", "server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/image/ArticleImageResizer.java"]
lines_added: 45
lines_deleted: 5
---

# 이미지 줄이기 OOM 근본 원인: 건너뛰며 읽기 간격 내림 계산과 동시 상한 없음 (ceilDiv·동시 2장)

`ArticleImageResizer`는 디코드 크기를 항상 목표 2배 이하로, 동시에 줄이는 장 수를 2장으로 묶음. 운영 힙 512MB(#150)는 이 상한을 전제로 계산한 값.

## 배경
- #150에서 힙을 4.4GB > 512MB로 묶으려 최대 부하 시험 중 발견
- 4799px 공지 이미지(목표 1200px) 동시 4장 업로드 시 힙 384MB·512MB 모두 `OutOfMemoryError`로 서버 종료
- 기존 운영은 힙 상한 4.4GB라 드러나지 않았음

## 결정
- 확인된 근본 원인 2개
  - 건너뛰며 읽기 간격 = `긴 변 / (목표 × 2)` 내림 > 4799 / 2400 = 1 > 4799² 통째로 디코드 (장당 69~92MB). 기사 이미지(목표 800px)도 3199px까지 통째 디코드 (장당 최대 41MB)
  - 줄이기 동시 실행 상한 없음 (관리자 공지 올리기·기사 이미지 스케줄러가 겹치면 누적)
- 간격을 올림(`Math.ceilDiv`)으로 > 디코드 긴 변 항상 목표 2배 이하 (1200px 목표면 최대 2400px, 장당 약 23MB). 나머지 축소는 그릴 때 보간이라 화질 차이 없음
- 동시 2장: 공정 `Semaphore`, 먼저 온 순서, `finally`에서 반납 (성공·실패 공통). 동시 디코드 메모리 최대 약 46MB
- 버린 대안: 논의 기록 없음

## 동작 변화
- 큰 이미지 디코드 메모리 감소: 공지 92MB > 23MB/장, 기사 41MB > 10MB/장
- 줄이기 요청이 몰리면 2장 넘는 요청은 줄 서서 대기

## 코드 위치
- `server/SB-Domain-Advisory/.../advisory/image/ArticleImageResizer.java > ArticleImageResizer` (`MAXIMUM_CONCURRENT_RESIZE_COUNT`, `resizeSlots`)
- `server/SB-Domain-Advisory/.../advisory/image/ArticleImageResizerTest.java > shrinksJustOverTwiceTargetImagesConcurrently()`

## 주의점
- 동시 장 수를 늘리거나 간격 계산을 내림으로 되돌리면 #150 힙 계산을 다시 해야 함
- 자리 대기는 `acquireUninterruptibly`: 줄이기가 몰리면 공지 올리기 응답이 잠깐 느려질 수 있음
- #149 제보 사진 다시 인코딩도 같은 리사이저(`resizeToJpeg`)를 씀 > 같은 동시 상한 적용 대상

## 검증
- 테스트: 4799×3000 JPEG 동시 4장 > 모두 1200×750
- 로컬 jar 최대 부하(임베딩 9,924건 + 4799px 공지 동시 4×5장 + 검색 동시 20)
  - 고치기 전: 384MB 5초, 512MB 9초 만에 OOM 종료 (살아 있는 힙 436MB, 전체 GC 31회)
  - 고친 뒤: 384MB·512MB 모두 20장 저장, 살아 있는 힙 최대 220~223MB, 512MB 전체 GC 11회·최장 134ms
- v0.12.0 운영 배포(2026-11-30), 힙 512MB 설정과 함께 반영, health UP

## 후속
- 없음

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/172
- https://github.com/Cassiiopeia/secbrief/pull/174 (#150 브랜치, 커밋 eba46fa)
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/172#issuecomment-7273987150
