---
type: issue-knowledge
id: "issue-10"
title: "서버 Synology Blue-Green 배포: 운영 설정은 Secret APPLICATION_PROD_YML 통째로 NAS에 기록 후 읽기 전용 마운트"
created: 2026-11-21
topics: ["deploy", "synology", "blue-green", "secret-management", "server-config"]
status: active
related: ["[[issue-5]]", "[[issue-40]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/10"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:46+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.3.0"
build_number: 8
issue: 10
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/10"
feature: "spring"
commit_base: "4bcdd1e325d3b746fc93760ad861fda3a48752e2"
commit_head: "d36e1251ea2ebd4758420ec9a759d7f083856b34"
commit_count: 2
merge_commit: "0d6fa381a462a305177a2ee949b0543e0c6ebd90"
changed_modules: [".github", "(root)", "server"]
main_files: [".github/workflows/PROJECT-SPRING-SIMPLE-CICD.yaml", ".github/workflows/PROJECT-SPRING-SYNOLOGY-SECBRIEF-CICD.yaml", ".github/workflows/PROJECT-COMMON-SYNOLOGY-SECRET-FILE-UPLOAD.yaml", "server/CLAUDE.md", "CLAUDE.md", "version.yml"]
lines_added: 646
lines_deleted: 509
config_keys: ["version.yml:metadata.template.options.excluded_workflows"]
env_or_secret_names: ["SERVER_HOST", "SERVER_USER", "SERVER_PASSWORD", "APPLICATION_PROD_YML", "DOCKERHUB_USERNAME", "DOCKERHUB_TOKEN"]
---

# 서버 Synology Blue-Green 배포: 운영 설정은 Secret APPLICATION_PROD_YML 통째로 NAS에 기록 후 읽기 전용 마운트

서버는 `deploy` 푸시로 NAS에 Blue-Green 무중단 배포, `https://api.secbrief.suhsaechan.kr`로 노출. 레포가 공개라 운영 설정은 이미지·레포 어디에도 없음.

## 배경
- 기존 `PROJECT-SPRING-SIMPLE-CICD` 사전 점검 실패: Secrets 미등록, 모노레포인데 `gradlew`·`Dockerfile`을 루트에서 찾음(실제는 `server/`).
- DB·컨테이너·이미지·도메인 미정. 공개 레포라 `application-prod.yml`을 넣을 수 없음.

## 결정
- 이미 운영 중인 passQL Synology 배포 방식을 secbrief에 맞춰 이식. 버린 대안: 논의 기록 없음. 기존 SIMPLE-CICD는 삭제 후 설치기 제외 목록 등록.
- 비밀값 원칙: 워크플로 값은 Secret 하나에 값 하나, 서버 실행 설정은 파일 통째(`APPLICATION_PROD_YML`). 키마다 Secret 분리 안 함.
- 운영 설정 경로: Secret > base64 전달 > NAS backend `config/application-prod.yml`(root 600, `.new` 작성 후 교체) > 컨테이너 `/app/config` 읽기 전용 마운트.
- jar 안에 `application-prod.yml`·`application-dev.yml`이 있으면 이미지 푸시 전에 실패(`SB-Web` bootJar exclude와 같은 목록).
- 배포 태그는 sha 기준. 수동 실행에 `rollback_image_tag` 주면 빌드 없이 그 태그로 롤백.
- DB: NAS 공용 PostgreSQL에 `secbrief` DB. 처음엔 전용 계정이었으나 후속으로 NAS 공용 계정으로 통일(사용자 요청, 다른 프로젝트와 같은 방식).
- Secret 파일 백업 워크플로 추가: 다시 받을 수 없는 서명 키 대비, main 푸시마다 NAS에 최신본·타임스탬프 사본 저장. 없는 Secret은 건너뜀.

## 동작 변화
- 교체 순서: 새 색 기동 > 컨테이너 헬스 + Traefik 경유 응답 통과 > 구 색 drain > 25초 대기 > 로그 압축 보관 > 제거. 실패 시 구 색 계속 서비스.
- 이미지 태그 3개(브랜치, 버전, `sha-짧은해시`). 컨테이너 `secbrief-back-blue`/`secbrief-back-green`.
- 도메인: Cloudflare DNS(DNS only) > DSM 리버스 프록시(443·80) > Traefik 8079, http는 https로 301. 인증서 Let's Encrypt(DSM 자동 갱신).

## 코드 위치
- `.github/workflows/PROJECT-SPRING-SYNOLOGY-SECBRIEF-CICD.yaml` (빌드·비밀 검사·Blue-Green·롤백)
- `.github/workflows/PROJECT-COMMON-SYNOLOGY-SECRET-FILE-UPLOAD.yaml` (Secret 백업)
- `version.yml > metadata.template.options.excluded_workflows` (SIMPLE-CICD 재설치 방지)
- `server/CLAUDE.md` 배포 표, 루트 `CLAUDE.md` 비밀값 관리·deploy 승격 규칙

## 주의점
- 운영 설정 키 추가: 로컬 `application-prod.yml` 수정 > Secret `APPLICATION_PROD_YML` 통째 교체 > 배포.
- `main` > `deploy` 승격은 PR 병합. 직접 푸시 시 `[skip ci]` 버전 커밋 때문에 배포 미실행([[issue-5]]).
- DB는 외부 주소로 접속: 공용 Postgres 이전·포트 변경 시 `APPLICATION_PROD_YML`도 함께 변경.
- Let's Encrypt 발급 제한: 같은 도메인 7일 5회.
- 배포 트리거 경로: `deploy` 푸시 중 `server/**` 또는 워크플로 파일 변경 시만.

## 검증
- 배포 run 성공, `/actuator/health` UP·`/api/health` 200, http 301, Flyway 적용, 릴리스 PR #14 자동 병합 확인.
- DB 계정 통일 후 재배포 성공(green healthy), 전용 계정은 접속 0건 확인 후 삭제.

## 링크
- 이슈 https://github.com/Cassiiopeia/secbrief/issues/10
- PR #13, 서버 문서 PR #16, 릴리스 PR #14
- 보고서 https://github.com/Cassiiopeia/secbrief/issues/10#issuecomment-7059282283
- 후속(DB 계정 통일) https://github.com/Cassiiopeia/secbrief/issues/10#issuecomment-7061927225
