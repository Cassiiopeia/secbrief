---
type: issue-knowledge
id: "issue-3"
title: "iOS TestFlight 배포는 EAS 없이 GitHub Actions: expo prebuild 후 mobile/ios-release 원본을 ios로 복사해 서명·업로드"
created: 2026-11-21
topics: ["ios", "testflight", "expo-prebuild", "code-signing", "deploy"]
status: active
related: ["[[issue-5]]", "[[issue-25]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/3"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["react-native-expo"]
app_version: "0.1.0"
build_number: 4
issue: 3
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/3"
feature: "react-native-expo"
commit_base: "f0f0bbf66585b8c6d4833d02a97fd155777ba25f"
commit_head: "9cec894113ce50be6c5ebb6d26db839a636fff79"
commit_count: 1
merge_commit: "dcaea4b019876ac67a10f446465d1c03b3f7ee3f"
changed_modules: ["mobile/ios-release", ".github", "mobile"]
main_files: [".github/workflows/PROJECT-REACT-NATIVE-EXPO-IOS-TESTFLIGHT.yaml", "mobile/ios-release/fastlane/Fastfile", "mobile/ios-release/ExportOptions.plist", "mobile/app.json"]
lines_added: 621
lines_deleted: 1
env_or_secret_names: ["IOS_BUNDLE_ID", "NODE_VERSION", "STORE_RELEASE_MODE", "APPLE_CERTIFICATE_BASE64", "APPLE_CERTIFICATE_PASSWORD", "APPLE_PROVISIONING_PROFILE_BASE64", "IOS_PROVISIONING_PROFILE_NAME", "APP_STORE_CONNECT_API_KEY_BASE64", "APP_STORE_CONNECT_API_KEY_ID", "APP_STORE_CONNECT_ISSUER_ID", "API_KEY_ID", "IOS_RUNNER"]
---

# iOS TestFlight 배포는 EAS 없이 GitHub Actions: expo prebuild 후 mobile/ios-release 원본을 ios로 복사해 서명·업로드

`deploy` 푸시 또는 수동 실행으로 iOS 앱을 TestFlight까지 올림. 심사 제출은 자동화 범위 밖.

## 배경
- iOS 배포 경로 없음(Android 워크플로만 존재). projectops에는 Flutter용 iOS TestFlight 템플릿만 있음.
- 서명 인증서·프로비저닝 프로파일·App Store Connect API 키·Secrets 미준비.

## 결정
- Flutter iOS TestFlight 템플릿의 구조·비밀값 이름·서명 방식을 그대로 따르고 빌드 단계만 Expo용: `expo prebuild` > `pod install` > `xcodebuild archive/export` > fastlane TestFlight 업로드.
- EAS 미사용: Android 워크플로와 같은 방식 유지. 그 밖의 대안 논의 기록 없음.
- 번호 결정·archive·IPA 검증·업로드 재시도는 기존 공용 스크립트 `ios_release.py` 재사용.
- `mobile/ios`는 prebuild 생성물이라 커밋 불가 > 배포 파일 원본은 `mobile/ios-release/`, 빌드마다 prebuild 뒤 `ios/`로 복사. 스크립트·fastlane은 원래 경로 그대로 사용.
- 버전은 `version.yml` 직접 읽기: `version_manager.sh get`은 읽으면서 다른 파일까지 동기화함.
- 서명: 팀 공용 Apple Distribution 인증서 재사용(인증서 3개 한도가 이미 참). 앱 전용 App Store 프로파일·ASC API 키 새로 생성.

## 동작 변화
- push는 항상 `store_only`(TestFlight까지). 실행 경로 조건: `mobile/**`, `version.yml`, 워크플로 파일.
- prebuild 직후 Info.plist 버전 두 값을 `$(MARKETING_VERSION)`·`$(CURRENT_PROJECT_VERSION)`로 교체: Expo 고정값이면 빌드 번호가 IPA에 안 들어가 IPA 번호 검증 실패.
- `app.json`: `ios.appleTeamId`(prebuild가 DEVELOPMENT_TEAM으로 사용), `usesNonExemptEncryption: false`(수출 규정 질문 생략).
- 앱 이름이 한글이라 prebuild 산출물이 `app.xcworkspace`/scheme `app` > `IOS_WORKSPACE`·`IOS_SCHEME` 환경변수로 전달.

## 코드 위치
- `.github/workflows/PROJECT-REACT-NATIVE-EXPO-IOS-TESTFLIGHT.yaml`
- `mobile/ios-release/ExportOptions.plist`, `mobile/ios-release/fastlane/Fastfile`
- `mobile/app.json > expo.ios`
- `.github/scripts/ios_release.py`

## 주의점
- 인증서·프로파일 만료 2027-10-29. 팀 공용 인증서를 폐기·교체하면 프로파일 재생성과 `APPLE_*` Secret 3개 교체 필요.
- `app.json` `name`을 영어로 바꾸면 Xcode 이름 변경 > 워크플로 `IOS_WORKSPACE`·`IOS_SCHEME`·`IOS_TARGET_DIRECTORY` 동시 변경.
- 프로파일에 푸시(`aps-environment`)·Sign in with Apple 권한 포함, 앱 entitlements는 당시 비어 있음. 번들 ID 기능을 바꾸면 프로파일 재생성.
- `store_prepare`·`store_submit` 미검증: Fastfile 메타데이터 경로가 레포 루트 기준이라 모노레포(`mobile/`)와 불일치.
- 한글 경로(로컬 worktree)에서 CocoaPods 인코딩 오류. CI 경로는 ASCII라 무관.

## 검증
- `actionlint`, `tsc`, `eslint`, `jest` 통과. 로컬 prebuild·pod install·archive까지(키체인 허용 창에서 중단).
- CI 수동 실행 1회 성공(약 25분), App Store Connect 빌드 0.1.0 `VALID`.

## 링크
- 이슈 https://github.com/Cassiiopeia/secbrief/issues/3
- PR #4
- 보고서 https://github.com/Cassiiopeia/secbrief/issues/3#issuecomment-7055937754
