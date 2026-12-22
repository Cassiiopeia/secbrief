# secbrief — 모노레포 마스터 인덱스 (AI 진입점)

시큐브리프는 **보안 뉴스·취약점 알림 앱**이다. 작업 대상 스택의 `CLAUDE.md`를 먼저 읽고
그 규칙을 따른다. 이 문서는 전체 네비게이션과 공통 규칙만 다룬다.

## 스택 네비게이션

| 스택 | 폴더 | 진입점 | 역할 |
|------|------|--------|------|
| App | `mobile/` | [mobile/CLAUDE.md](mobile/CLAUDE.md) | React Native(Expo) 모바일 앱 (Android, iOS) |
| Backend | `server/` | [server/CLAUDE.md](server/CLAUDE.md) | Spring 멀티모듈 (수집·정리·알림·API) |
| Site | `site-src/` > `site/` | `site-src/build_site.py` | 소개 사이트 secbrief.suhsaechan.kr (생성기·문구 원본은 site-src, 결과 site/ 는 손으로 안 고침. 배포 `bash site-src/synology/deploy_synology.sh`, 주간 브리핑은 PROJECT-SITE-SYNOLOGY-DEPLOY) |
| Brand | `brand/` | `brand/brand-colors.json` | 브랜드 색·아이콘 단일 원본 |
| Docs | `docs/` | `docs/superpowers/specs/` | 기획·설계 문서 |

**통신 구조**: app ──(/api)──> server(Spring) ──> 공개 보안 공지 출처·AI 제공자.
앱은 **server하고만 통신**한다. 외부 출처와 AI 제공자를 앱에서 직접 부르지 않는다.

## 브랜치 전략 · 배포

```
이슈 브랜치 (YYYYMMDD_#번호_제목)
  ↓ PR
develop  ← 작업 브랜치 (이슈 PR이 모이는 곳, RN CI 실행)
  ↓ 릴리스 PR (/pro-changelog-deploy)
main     ← 기본 브랜치 (버전 확정·릴리스 노트, 배포 안 됨)
  ↓ main 을 deploy 로 올림
deploy   ← 배포 브랜치 (푸시되면 Play 스토어·TestFlight 업로드·서버 배포)
```

- 이슈 브랜치는 `develop`에서 따고, PR도 `develop`으로 보낸다.
- `develop`·`main`·`deploy`에 직접 커밋하지 않는다.
- `deploy` 푸시는 곧 스토어·서버 배포다. 사용자가 "배포해줘"라고 할 때만 올린다.
- `main` > `deploy` 승격은 **PR 병합**으로 한다. main 최신 커밋은 대개 `[skip ci]` 버전 커밋이라, 직접 푸시하면 푸시로 도는 배포가 전부 건너뛰어진다.

## 비밀값 관리 (공개 레포)

- 워크플로가 쓰는 값은 GitHub Secret 하나에 값 하나: `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `SERVER_HOST`, `SERVER_USER`, `SERVER_PASSWORD`, 스토어 서명 키.
- 서버 실행 설정은 파일 통째로 Secret 하나: `APPLICATION_PROD_YML` (= `application-prod.yml` 전체). 키가 늘면 파일을 고쳐 Secret 을 통째로 바꾼다.
- 배포 때 NAS `/volume1/projects/secbrief/backend/config/`에 기록하고 컨테이너 `/app/config`에 읽기 전용으로 마운트한다. 이미지는 공개라 jar 에 넣지 않는다.
- `PROJECT-COMMON-SYNOLOGY-SECRET-FILE-UPLOAD`가 main 푸시마다 Secret 파일을 NAS `github_secret/`에 백업한다.
- `version.yml`이 버전의 단일 원본이다. 워크플로가 올리며 손으로 고치지 않는다.
- 루트 `README.md`의 `## 최신 버전 :` 줄도 워크플로가 관리한다.

## 서비스 원칙

기능을 추가·변경할 때 아래를 어기지 않는지 확인한다.

1. **근거는 공개 자료만 쓴다.** KISA, 제품 공식 보안 공지, NVD 같은 공개 출처만 수집한다.
   회사 내부 자료(사내 메신저 공지, 내부 조치 일정, 고객사 정보)는 수집·예시·시험 데이터 어디에도 넣지 않는다.
2. **영향 버전과 조치 버전은 원문에 있는 값만 싣는다.** AI가 정리하더라도 버전 숫자를 만들거나 추정하지 않는다.
   원문에 없으면 "원문에 없음"으로 두고 원문 링크를 함께 보여 준다.
3. **기사 본문을 옮겨 싣지 않는다.** 언론 기사는 제목, 링크, 직접 쓴 요약만 싣는다.
4. **모든 정리 글에 출처 링크를 붙인다.** 사용자가 원문을 바로 확인할 수 있어야 한다.
5. **수집·AI가 실패해도 화면은 열린다.** 실패한 항목은 원문 링크만으로라도 보여 준다.

## 문구 규칙 (화면에 나가는 모든 글)

- 한국어 **해요체 · 능동형 · 긍정형**으로 쓴다. (`저장되었습니다` ❌ → `저장했어요` ✅)
- 오류 화면에는 사용자 문구와 함께 **에러 코드**를 보여 준다.

## 공통 금지 규칙 (모든 스택)

- **`git push`는 사용자가 명시적으로 요청할 때만** 한다.
- **비밀값 커밋 금지** — `.env*`, 토큰, API 키, 서명 키, firebase 서비스 계정 파일.
- **커밋 메시지에 Co-Authored-By 태그 금지.**
- **파일 삭제는 사용자 허락 후.**
- **답변은 항상 한국어로** (코드·커맨드 제외).
- **모르면 모른다고 말한다.** 추측하지 않는다.
- **코드 주석은 간결한 한국어로**, WHY 중심으로 쓴다.

## 검증

| 스택 | 명령 |
|---|---|
| mobile | `npx tsc --noEmit`, `npx expo lint`, `npx jest` |
| server | `./gradlew compileJava` (Java 21) |

통과를 확인하기 전에 완료라고 말하지 않는다. 돌리지 않았으면 보고에 "안 돌림 (이유)"라고 적는다.

## 아키텍처 규칙 테스트

**테스트는 50개 미만, 다섯 종류만**: 돈(결제·환불·크레딧) · 이용자 데이터 삭제·이전 · 로그인·권한·개인정보 노출 · 큰 장애 재발 방지 · 구조 규칙 검사. 문구·색·배치·단순 매핑·목으로만 도는 시험은 붙이지 않는다.

- 앱: `mobile/tests/architecture/architecture-rules.test.ts` (`npx jest`).
- 서버: `docs/architecture/rules/<id>.rule` 을 `SB-Common` 의 `architecture.ArchitectureRulesTest` 가 검사한다 (`./gradlew :SB-Common:test`).
- `<id>.allow` 는 규칙을 만들 때 있던 위반 목록이다. 줄을 빼기만 하고 더하지 않는다. 새 위반은 코드를 고친다.

<!-- pro-brain:begin (managed by /pro-brain; settings live in version.yml) -->
## 프로젝트 지식 (pro-brain)

나중에도 유효한 프로젝트 지식(결정, 이유, 주의점)은 `knowledge/` 폴더에 노트로 남긴다. 팀 브레인에도 바로 기록한다.

- **언제 남기나**: `/pro-report`로 이슈 보고서를 올린 뒤, 이슈를 닫기 전에 `/pro-brain`을 실행한다 (이슈마다 노트 1건).
- **왜 이렇게 됐는지, 무엇을 정했는지 답하기 전에**: 팀 브레인 MCP(`gbrain-secbrief`)에서 먼저 찾는다. 연결돼 있지 않으면 `knowledge/` 폴더를 읽는다 (주제, 파일, 이슈 번호로 검색).
- 사소한 변경은 이유 한 줄로 건너뛴다. 비밀값, 개인정보, 대화 내용은 노트에 넣지 않는다.
- 설정: `version.yml` > `metadata.template.options.knowledge`.
<!-- pro-brain:end -->
