---
type: issue-knowledge
id: "issue-5"
title: "브랜치 3단 구조 develop > main > deploy, main에서 deploy 승격은 PR 병합(skip ci 버전 커밋 때문)"
created: 2026-11-21
topics: ["branch-strategy", "release-workflow", "deploy", "projectops"]
status: active
related: ["[[issue-10]]", "[[issue-3]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/5"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:45+09:00"
captured_by: "pro-brain"
project: "secbrief"
app_version: "0.2.0"
build_number: 5
issue: 5
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/5"
feature: "config"
commit_base: "6cf2cb02fec1e5f1e257c65fa44ad42b58d73e42"
commit_head: "a19459c40ce1eb87c442b90154def092e6e7b9ac"
commit_count: 1
merge_commit: "598f26ef87a67ee06cd7c1323badb8b722d37eba"
changed_modules: [".github", "(root)"]
main_files: [".github/scripts/expo_app.py", ".github/workflows/PROJECT-COMMON-AI-PR-SUMMARY.yaml", ".github/scripts/version_manager.py", ".github/scripts/github_output.py", ".github/scripts/build_number.py", ".github/scripts/ios_release.py", ".github/.projectops/baseline.json", "CLAUDE.md"]
lines_added: 571
lines_deleted: 45
config_keys: ["version.yml:metadata.development_branch", "version.yml:metadata.deploy_branch"]
env_or_secret_names: ["GITHUB_OUTPUT", "GITHUB_ENV", "GEMINI_API_KEY", "OPENAI_API_KEY", "ANTHROPIC_API_KEY", "GROQ_API_KEY", "MISTRAL_API_KEY", "MODEL_API_KEY", "BASE_REF"]
---

# 브랜치 3단 구조 develop > main > deploy, main에서 deploy 승격은 PR 병합(skip ci 버전 커밋 때문)

작업은 `develop`, 버전 확정·릴리스 노트는 `main`, 스토어·서버 배포는 `deploy` 푸시로만 실행.

## 배경
- 개발 브랜치와 기본 브랜치가 모두 `main`: 작업 PR·릴리스 PR 혼재, CI 버전·체인지로그 커밋이 작업 브랜치에 바로 쌓임.
- 릴리스 워크플로 head 조건이 `main`이라 head·base가 같아 릴리스 PR 파이프라인 동작 불가.
- 배포 트리거 `deploy`는 설정돼 있었지만 원격 브랜치 없음.

## 결정
- projectops 공식 3단 구조(`release_shape: three_tier`) 채택: `develop`(이슈 PR 집결) > `main`(릴리스 PR로 버전 확정) > `deploy`(배포).
- `deploy`는 첫 배포 시점에 생성: 생성 푸시만으로 스토어 배포가 실행되기 때문.
- `PROJECT-REACT-NATIVE-EXPO-PROJECTOPS-APP-BUILD-TRIGGER.yaml`은 설치 안 함: `repository_dispatch`를 받는 빌드 워크플로가 레포에 없어 넣어도 댓글 빌드 미동작.
- QA 봇 `작업전` > `status: todo` 템플릿 차이는 미반영: 이 레포는 한국어 라벨 사용.
- 버린 대안: 논의 기록 없음.

## 동작 변화
- `version.yml` `metadata.development_branch`·`deploy_branch` = `develop`, `deploy_trigger_branch` = `deploy`.
- 릴리스 워크플로 PR head 조건 `develop`, RN CI push 실행 브랜치 `develop`.
- 이슈 브랜치는 `develop`에서 따고 PR도 `develop`으로.
- projectops 4.108.0 공용 스크립트 갱신(GitHub 출력 함수를 `github_output.py` 하나로 통합), AI PR 요약 워크플로 추가.

## 코드 위치
- `version.yml > metadata.development_branch`
- `.github/workflows/PROJECT-COMMON-RELEASE-CHANGELOG.yaml` (릴리스 PR head 조건)
- `.github/workflows/PROJECT-REACT-NATIVE-EXPO-CI.yaml` (push 브랜치)
- `CLAUDE.md` 브랜치 전략 섹션

## 주의점
- 릴리스 워크플로는 `pull_request_target`: base(`main`) 쪽 파일로 실행. 조건을 고쳐도 base에 반영되기 전 릴리스 PR은 자동 병합 skip(첫 릴리스 PR #7은 수동 병합).
- `main` 최신 커밋은 대개 `[skip ci]` 버전 커밋. 그대로 `deploy`에 푸시하면 푸시 트리거 배포가 전부 건너뜀. 승격은 PR 병합으로(규칙은 [[issue-10]]에서 CLAUDE.md에 기록). 이번엔 배포 워크플로 3개를 `workflow_dispatch`로 수동 실행.
- 설치기는 사용자가 고친 워크플로를 덮어쓰지 않음: 충돌분 최신 템플릿은 `.github/.projectops/incoming/`.
- 배포 전 `origin/main`을 `develop`에 병합해야 버전 파일 충돌 방지.

## 검증
- 워크플로 YAML 파싱·공용 스크립트 `py_compile` 통과.
- PR #6 병합, 릴리스 PR #7 > v0.2.1. Play 스토어·TestFlight 배포 성공, 서버 배포는 기존 설정 미비로 실패([[issue-10]]에서 해결).
- 다음 릴리스 PR #14 자동 병합으로 head 조건 실측(issue-10 보고서).

## 후속
- projectops 개선 Cassiiopeia/projectops#1248: 마법사에서 배포 브랜치 입력, 비대화형 개발 브랜치 값 반영.

## 링크
- 이슈 https://github.com/Cassiiopeia/secbrief/issues/5
- PR #6, 릴리스 PR #7
- 보고서 https://github.com/Cassiiopeia/secbrief/issues/5#issuecomment-7057503101
