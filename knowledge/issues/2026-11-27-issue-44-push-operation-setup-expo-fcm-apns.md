---
type: issue-knowledge
id: "issue-44"
title: "푸시 알림 운영 설정 위치: Expo 프로젝트 ID는 앱 .env, FCM 발송 전용 계정, 공유 팀 APNs 키"
created: 2026-11-27
topics: ["push-alert", "expo", "fcm-apns", "app-env", "play-data-safety"]
status: active
related: ["[[issue-33]]", "[[issue-40]]", "[[issue-25]]", "[[issue-3]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/44"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:49+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["react-native-expo"]
app_version: "0.6.0"
build_number: 14
issue: 44
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/44"
feature: "react-native-expo"
commit_base: "4a0abbf764f1080b089802951111ee4d81b0d32b"
commit_head: "378d9f7abd3682869080f7abadd1dddf189351cd"
commit_count: 1
merge_commit: "1fe97330f24caa5d830c16dbc0369d4e3abb4dca"
changed_modules: ["site", "mobile"]
main_files: ["site/delete-data.html", "mobile/CLAUDE.md", "site/support.html"]
lines_added: 28
lines_deleted: 1
---

# 푸시 알림 운영 설정 위치: Expo 프로젝트 ID는 앱 .env, FCM 발송 전용 계정, 공유 팀 APNs 키

푸시 발송 경로는 앱(Expo 프로젝트 ID로 토큰 발급) > 서버(Expo 푸시 서비스) > FCM·APNs. 실기기 수신 확인 완료.

## 배경
- #33 푸시 코드가 v0.5.0에 들어갔지만 앱 빌드에 Expo 프로젝트 ID가 없어 알림 스위치가 잠긴 상태
- Expo 프로젝트·발송 인증정보(FCM, APNs)가 없어 서버가 보내도 기기에 도착 불가
- 푸시 토큰 수집으로 Play 데이터 보안 선언("수집 안 함")이 실제와 불일치

## 결정
- Expo 프로젝트 ID는 앱 `.env` 한 곳(Secret `ENV_FILE`)에 둠 (#40의 비밀값 한 곳 원칙)
- Android: 역할 하나만 가진 FCM 발송 전용 서비스 계정 키를 Expo 프로젝트에 등록 (최소 권한)
- iOS: 새 키를 만들지 않고 기존 팀 APNs 키 재사용, 배포 프로파일에 푸시 권한이 이미 있어 프로파일 신규 생성 없음
- 서버 운영 설정에 우리 Expo 프로젝트 이름(`@계정/slug`)을 넣어 다른 프로젝트 토큰을 걸러냄
- Play 데이터 보안 선언을 기기 ID 수집으로 수정해 검토 제출
- 대안 논의 기록 없음

## 동작 변화
- 앱 `.env`: `EXPO_PUBLIC_EAS_PROJECT_ID`, `IOS_PUSH_APS_ENVIRONMENT` 추가 > iOS 권한 `aps-environment = production`
- 서버 `application.yml`: `secbrief.push.expo.experience-id` (환경변수 `EXPO_EXPERIENCE_ID`), 선택 `access-token` (`EXPO_ACCESS_TOKEN`)
- 사이트: 데이터 삭제 안내 페이지 추가, 지원 페이지 삭제 문구를 푸시 토큰 기준으로 수정
- `mobile/CLAUDE.md`에 푸시 설정 위치와 교체 방법 정리

## 코드 위치
- `site/delete-data.html`, `site/support.html`
- `mobile/CLAUDE.md` > 「푸시 알림 설정」 절
- `server/SB-Web/src/main/resources/application.yml` > `secbrief.push.expo`
- `server/SB-Domain-Member/.../member/push/ExpoPushSender.java > send()` (발송 쪽, #33)

## 주의점
- APNs 키는 다른 앱과 같이 쓰는 팀 키: 키를 바꾸면 Expo 프로젝트에도 다시 등록
- 인증정보 실물 위치는 로컬 문서로만 관리, 레포에 비밀값 없음
- 기사 2건 이상 묶음 알림에 `articleId`가 없어 누르면 첫 화면만 열림 > #70에서 `notificationId`로 알림 상세 이동
- 새벽 발송(00:51) 확인 > 방해 금지 시간 필요 (#70)

## 검증
- FCM 키: 실발송 없는 검증 호출에서 권한 통과 (가짜 토큰이라 `INVALID_ARGUMENT`)
- APNs 키: secbrief 번들 ID로 인증 통과 (가짜 토큰이라 `BadDeviceToken`)
- 앱 번들에 프로젝트 ID 포함 확인, v0.6.1·v0.7.0 Play·Firebase·TestFlight 업로드 성공
- 2026-11-27 사용자 실기기에서 긴급 알림 수신 확인 (에뮬레이터는 저장 공간·메모리 문제로 설치 실패)

## 후속
- 알림 누름 이동, 방해 금지 시간: #70
- 누름 이동 배포 후 확인: #76 E2E

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/44
- PR #45
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/44#issuecomment-7186914451
- 실기기 수신 확인: https://github.com/Cassiiopeia/secbrief/issues/44#issuecomment-7198698006
