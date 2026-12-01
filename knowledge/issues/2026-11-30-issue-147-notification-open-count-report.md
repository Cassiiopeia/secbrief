---
type: issue-knowledge
id: "issue-147"
title: "알림 열람 수 집계: 앱이 알림을 열 때 POST /api/v1/notifications/{id}/opens 를 실행당 번호마다 1번, 응답 안 기다림"
created: 2026-11-30
topics: ["notifications", "push", "metrics", "mobile"]
status: active
related: ["[[issue-124]]", "[[issue-44]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/147"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["react-native-expo"]
app_version: "0.10.1"
build_number: 23
issue: 147
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/147"
feature: "react-native-expo"
commit_base: "2377a8cc569434ff97ba5a22643027e101f936b4"
commit_head: "07530585bc17300a94080003e2b2bbea4be759b5"
commit_count: 1
merge_commit: "8aa468f5f646a9305134641b1ee8fae9fa70dedf"
changed_modules: ["mobile/src", "mobile/tests"]
main_files: ["mobile/tests/features/notification-open-reporter.test.ts", "mobile/src/features/notifications/notification-open-reporter.ts", "mobile/tests/data/secbrief-api-client.test.ts", "mobile/src/features/notifications/notification-launch-effects.tsx", "mobile/src/data/sources/notification-source.ts", "mobile/src/data/sources/secbrief-api-client.ts", "mobile/src/features/notifications/notification-inbox-list.tsx"]
lines_added: 86
lines_deleted: 5
---

# 알림 열람 수 집계: 앱이 알림을 열 때 POST /api/v1/notifications/{id}/opens 를 실행당 번호마다 1번, 응답 안 기다림

관리자 알림 기록의 누름 수는 앱이 보내는 열람 보고로 쌓임. 중복 방지는 앱 실행 단위 메모리 기준.

## 배경
- 서버 쪽 `POST /api/v1/notifications/{id}/opens`(본문 없음, 204)는 #129에서 완료
- 앱이 보고하지 않아 관리자 알림 기록 누름 수가 0으로 보임

## 결정
- 보고 경로 2개: 푸시 알림을 눌러 열 때, 알림함에서 알림을 열 때
- 응답 기다리지 않음: 보고는 부가 기능이라 느린 네트워크·서버 거절이 화면 이동을 막으면 안 됨 > promise 기다리지 않고 `catch`로 거부 흡수
- 앱 실행 1번에 알림 번호마다 1번: 메모리 `Set`으로 기억. 상세에서 뒤로 갔다 다시 열 때마다 세면 부풀어서. 기기 저장은 하지 않음 (이슈 기준 "앱 세션당 1회")
- 보고기는 전송 함수를 주입받는 생성 함수 > 네트워크 없이 테스트
- 버린 대안: 논의 기록 없음

## 동작 변화
- 새 빌드 설치 기기에서 알림을 열면 누름 수 집계 시작
- API 클라이언트에 본문 없는 POST `postApiWithoutBody` 추가 (2xx 성공, 그 밖은 `AppFailure`)

## 코드 위치
- `mobile/src/features/notifications/notification-open-reporter.ts > createNotificationOpenReporter()`, `reportNotificationOpenedOnce()`
- `mobile/src/features/notifications/notification-launch-effects.tsx` (기존 `markNotificationOpened` 옆)
- `mobile/src/features/notifications/notification-inbox-list.tsx > openNotification`
- `mobile/src/data/sources/notification-source.ts > sendNotificationOpen()`
- `mobile/src/data/sources/secbrief-api-client.ts > postApiWithoutBody()`

## 주의점
- 앱을 껐다 켜면 같은 알림이 한 번 더 셀 수 있음. 서버 집계 기준(사용자·기기 단위 중복 제거)을 바꾸면 보고기 정책도 함께 맞춤
- 보고 실패는 로그 없이 조용히 넘김 > 누름 수가 0이면 앱보다 서버 응답(404·405)부터 확인
- 푸시 알림을 눌러 여는 경로는 실기기·시뮬레이터에서 직접 확인하지 못함 (코드상 `markNotificationOpened`와 같은 시점)
- 웹 QA용 운영 GET 전용 프록시는 POST를 405로 막음 (앱 동작에는 영향 없음)

## 검증
- 단위 테스트: 같은 번호 1번만, 끝나지 않는 요청이어도 곧바로 반환, 거부돼도 처리되지 않은 거부 없음, 204 성공·404 > `HTTP_404`
- 웹: 알림함 > 열기 시 POST 1건, 다시 열 때 POST 없음, 실패해도 상세로 이동
- v0.12.0 앱 빌드(TestFlight·Play 내부 테스트) 포함, 심사 제출 없음

## 후속
- 없음

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/147
- https://github.com/Cassiiopeia/secbrief/pull/173 (커밋 0753058)
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/147#issuecomment-7273982042
