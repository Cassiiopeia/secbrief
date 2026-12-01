---
type: issue-knowledge
id: "issue-25"
title: "테스트 APK는 Firebase App Distribution internal 그룹으로 배포, Play 업로드 서비스 계정 키 Secret 공용"
created: 2026-11-24
topics: ["firebase-app-distribution", "android", "test-build", "service-account"]
status: active
related: ["[[issue-3]]", "[[issue-44]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/25"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
app_version: "0.4.2"
build_number: 11
issue: 25
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/25"
feature: "env"
commit_base: "a9c23482d5e3695709c9672ad1b0ed56e2fdf8e0"
commit_head: "fd0c5af31ff71c0ff44011e9e2700bc8425b8ad3"
commit_count: 1
merge_commit: "0d86bba7ed7717cda88dd6fae334d34c7bef8465"
changed_modules: [".github"]
main_files: [".github/workflows/PROJECT-REACT-NATIVE-EXPO-ANDROID-TEST-APK.yaml"]
lines_added: 47
lines_deleted: 1
env_or_secret_names: ["GOOGLE_PLAY_SERVICE_ACCOUNT_JSON_BASE64", "FIREBASE_APP_ID", "FIREBASE_TESTER_GROUP"]
---

# 테스트 APK는 Firebase App Distribution internal 그룹으로 배포, Play 업로드 서비스 계정 키 Secret 공용

테스트 APK 워크플로가 빌드 뒤 APK를 Firebase App Distribution `internal` 그룹에 올리고 테스터에게 초대 메일 발송.

## 배경
- 팀원에게 테스트 빌드를 APK 파일 직접 전달 > 설치 안내·버전 관리 번거로움.

## 결정
- secbrief 전용 Firebase 프로젝트(Spark 요금제) + App Distribution. Analytics는 꺼서 추가 사용자 데이터 수집 없음.
- 새 서비스 계정·키·Secret 만들지 않음: 기존 Play 업로드 서비스 계정에 Firebase 앱 배포 관리자(roles/firebaseappdistro.admin) 역할 하나만 추가, `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON_BASE64` 재사용. 이슈 초안의 `FIREBASE_SERVICE_ACCOUNT_JSON` 새 Secret 계획은 폐기.
- `FIREBASE_APP_ID`·`FIREBASE_TESTER_GROUP`(`internal`)은 비밀 아님 > 워크플로 env.
- `google-services.json`은 레포 밖 비밀 폴더 보관(커밋 안 함).
- 그 밖 대안 논의 기록 없음.

## 동작 변화
- 순서: APK 빌드 > 기존 `upload-artifact` > APK 경로 찾기 > 서비스 계정 키 임시 파일 > `wzieba/Firebase-Distribution-Github-Action@v1` 업로드 > 키 파일 삭제(`if: always()`).
- Secret 없으면 업로드 건너뛰고 빌드는 성공 처리.
- 빌드 타임아웃 45분 > 90분: 네이티브 ABI 빌드가 45분에 취소된 이력.

## 코드 위치
- `.github/workflows/PROJECT-REACT-NATIVE-EXPO-ANDROID-TEST-APK.yaml` (App Distribution 업로드 단계)

## 주의점
- 서비스 계정 키가 Play 업로드와 공용 Secret 하나: 키 교체 시 Play 업로드·App Distribution 동시 영향.
- `GOOGLE_SERVICES_JSON` Secret 값이 이 Firebase 프로젝트용인지 미확인 > 푸시 연동 때 확인 필요([[issue-44]] 푸시 운영 설정 참고).
- 테스터 초대 메일은 그룹 첫 출시 때 발송.

## 검증
- PR #31 develop 병합 후 `workflow_dispatch` 실행 성공: 0.4.2 (11) 업로드·테스터 배포 로그 확인, Firebase 콘솔 출시 버전과 초대 2명 확인.

## 링크
- 이슈 https://github.com/Cassiiopeia/secbrief/issues/25
- PR #31
- 보고서 https://github.com/Cassiiopeia/secbrief/issues/25#issuecomment-7116316781
