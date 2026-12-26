# secbrief 서버 (Spring Boot)

공통 규칙은 루트 [CLAUDE.md](../CLAUDE.md)를 따른다. 이 문서는 서버 전용 규칙이다.

## 스택

Java 21, Spring Boot 3.5.16, Gradle 멀티모듈, PostgreSQL, Flyway. 패키지 `kr.suhsaechan.secbrief`.
의존성 저장소는 mavenCentral 만 쓴다.

## 모듈 (의존은 아래에서 위로만)

| 모듈 | 역할 |
|---|---|
| `SB-Common` | ErrorCode, CustomException, 표준 응답(ApiResponse, ErrorResponse), BaseEntity |
| `SB-Domain-Member` | 푸시 기기(토큰, 켠 알림 종류, 방해 금지 시간), 알림함 기록(긴급 알림·공지사항), 보류 푸시, 푸시 발송 규약과 Expo 구현 |
| `SB-Domain-Advisory` | 수집한 보안 공지·뉴스, 취약점, 관심 제품 |
| `SB-Domain-Operation` | 운영 감시: 감지 기록·대상별 기준, 운영자 알림 기기·보낸 기록, 웹 알림 발송(RFC 8291 암호화·RFC 8292 VAPID, JDK HTTP) (#167) |
| `SB-Application` | 여러 도메인을 묶는 유스케이스 (수집, AI 제목 분석·요약, 임베딩, 긴급 알림·알림함·공지·방해 금지, 이미지 저장) |
| `SB-Web` | 시작점, Controller, 전역 예외 처리, 스케줄러, Flyway 마이그레이션 |
| `SB-Tool` | 로컬 전용 도구 (요약 하네스 평가, 밀린 요약 적재). 서버 이미지에 들어가지 않음 |

## 규칙

- 예외는 `CustomException(ErrorCode)` 하나만 던진다. 도메인별 예외 클래스를 만들지 않는다.
- 목록 API 의 `size` 는 거부하지 않고 조정한다 (`PageSizePolicy`: 없음·1 미만 > 기본값, 최대 초과 > 최대값). 기사 목록·검색·인기 키워드·알림함 공통 (#85).
- 성공 응답은 `ApiResponse.of(data)`, 실패 응답은 전역 예외 처리가 `ErrorResponse`로 만든다.
- 스키마 변경은 Flyway 파일로만 한다 (`ddl-auto: validate`). 파일명은 `V{version.yml 버전}__설명.sql`.
  기존 행을 앱 코드와 같은 변환으로 고쳐야 할 때만 Java 마이그레이션(`SB-Web` `db.migration.V{버전 _ 구분}__설명`)을 쓴다 (예: 논문 LaTeX 악센트 `LatexAccentDecoder`, #200).
- 논문 제목·저자의 LaTeX 악센트(`D\"orre`, `\v{S}alko`, `\ss`)는 정규화(`PaperNormalizer`)에서 `LatexAccentDecoder` 한 곳으로 유니코드로 바꾼다. 수식 명령(`\alpha`, `\vec{x}`)은 그대로 둔다 (#200).
- 저장된 논문의 초록 다시 받기는 출처 초록 사용이 `SUMMARIZE` 인 출처만 `PaperAbstractFetcher` 구현(수집 방식마다 1개)으로 한다. arXiv 대신 찾기는 제목 정규화 키(`PaperTitleKey`) 완전 일치만 쓰고, 학회 초록은 요약 뒤 지운다 (#221).
- 주기 작업은 `SB-Web`의 `web.scheduler` 패키지에 둔다.
- 홈 화면 위젯 요약 `GET /api/v1/widget/summary` (공개, #325): 서울 오늘 긴급 기사 수 + 72시간 안 최근 긴급 1건(번호·제목, 없으면 null). 철회 제외, 오늘 화면 긴급 띠와 같은 기준 (`WidgetSummaryQueryService`). 위젯이 갱신마다 부르는 가벼운 응답이라 `/api/v1/today` 를 쓰지 않고, 화면 요청 집계(`ApiUsageGroup`)에는 넣지 않는다.
- JSON·HTML 응답은 Spring 이 gzip 한다 (`server.compression`, 1KB 이상). 앞단 DSM nginx·Traefik 은 압축하지 않는다 (#134).
- 기사 이미지 `GET /api/v1/articles/{id}/image?width=` 는 240·480 사본 또는 저장본(800)으로 맞춘다 (`ArticleImageWidthPolicy`, 거부 없음). 사본은 처음 요청 때 만들어 MinIO `{저장본 키}_w{폭}.jpg` 에 1번 저장하고, 응답은 메모리 캐시(32MB)·ETag(304) (#134).
- 검색은 글자 일치를 먼저 찾고, 의미 검색 준비(질의 임베딩 캐시 2천 건·하루 + 임베딩 캐시 최신화)를 검색 시작부터 800ms 까지만 기다린다. 늦으면 글자 결과만 응답하고 준비는 계속돼 같은 질의 다음 검색에 쓴다. 의미 결과가 있으면 그 뒤에 글자 결과를 이어 붙인다 (`ArticleSearchService`, #135).
- 비밀값은 환경변수로만 받는다. `application-dev.yml`, `application-prod.yml`은 커밋하지 않는다.
- 로그는 영어로 쓰고 기능 접두사를 붙인다 (`[advisory collect] failed 502 : ...`). 외부에서 들어온 값은 정리한 뒤 넣는다.
- 클라이언트가 끊은 연결(Broken pipe, `ClientAbortException`, `AsyncRequestNotUsableException`)은 전역 예외 처리가 debug 한 줄만 남기고 응답을 쓰지 않는다 (판정은 Spring `DisconnectedClientHelper`, #58).
- 기동할 때 이 서버보다 먼저 시작해 끝나지 않은 수집 기록은 `FAILED` + `COLLECT_INTERRUPTED` 로 표시한다 (`UnfinishedCollectRunCleaner`). 새 상태값을 만들지 않는 이유: 배포 전환·되돌리기 중 이전 서버가 읽지 못함. 관리자 출처 표의 최근 실패 사유는 "중단됨"으로 보인다 (#58).

- 기사 요약은 브리핑 구조다 (한 줄 결론·무슨 일·왜 중요·영향 대상·대응, #67). 작성 규칙은 `SB-Domain-Advisory/src/main/resources/summary-harness/*.md` 가 단일 원본이다 (공통 규칙 + 글 종류별 안내 + 고쳐 쓰기 + 한 줄 결론 줄이기).
  고칠 때는 [docs/summary-harness](../docs/summary-harness/README.md) 의 평가 순서로 이전 판과 비교한다. 요약 1건의 제공자 호출은 시도마다 최대 3회다 (작성 > 고쳐 쓰기 > 거부 이유가 한 줄 결론 길이뿐이면 `shorten-one-line.md` 로 한 줄 결론만 줄이기, #274).
  관리자 다시 요약의 원문 다시 받기에는 CISA KEV(카탈로그)·GitHub 권고(권고 1건 API)도 포함한다.
  영향 대상의 버전 경계는 사실 값의 영향 버전과 대조한다 (`AffectedVersionRangePolicy` 한 곳: 상한 누락, 전체 버전 표현, 경계 낱말 뒤바뀜, 경계를 쓴 글에 사실 값의 상한 숫자나 "조치 버전 미만"이 없음(커밋 기반 버전·대상 패키지를 특정할 수 없는 글은 제외)).
- 영향 버전 사실 값이 있으면 영향 대상 범위와 조치 버전 대응은 서버가 읽을 때 만든다(`FactVersionSentencePolicy`, `Article.getDisplayBrief()`). 새 요약은 어느 필드든 버전 숫자를 거부한다(`VersionClaimPolicy.hasVersionFacts`, 입력의 `versionsFromData`). 사실 값이 없으면 AI 조건은 버전 숫자가 원문에 글자 그대로 있을 때만 남고, 조건이 없으면 "버전은 원문에서 확인해 주세요". NVD 영향 버전 범위 사실 값은 CPE 우선, 없으면 설명의 정형 표현만(`NvdDescriptionVersionPolicy`: Oracle 지원 버전 나열, 제품 1개의 from 범위 목록, 조건 1개. 모호하면 뽑지 않음), 예전 기사는 `NvdVersionRangeBackfillService` 가 1회 채운다(페이지마다 위치를 `source_change_check` 에 남기고 실패·중단하면 그다음부터). NVD 기간 읽기는 페이지 실패 시 10·20·40초 뒤 3번 다시 요청한다 (#286).
  어긋나면 고쳐 쓰기 1회, 그래도 어긋나면 조건을 사실 값 글로 대체한다. 이런 브리핑은 완료 상태여도 관리자 다시 요약이 된다 (#279).
  이전 구조 열(`summary`, `summary_key_points`, `summary_action_guide`)은 브리핑에서 옮긴 값을 함께 저장한다 (`ArticleBrief.toLegacySummary` 한 곳, 이전 앱 빌드용).
  상세 응답 `isSummaryPending` 은 `summary_status = PENDING` 일 때만 true 다 (입력 없음·실패·완료는 false, 앱은 true 일 때만 "준비 중" 카드, #87).
  대기 기사는 `summaryPendingReason` 으로 쉬는 사유를 함께 준다: 오늘 요약 호출 상한(또는 긴급 소식 몫만 남음) `DAILY_LIMIT`, AI 예산(하루·이번 달) 소진 `AI_BUDGET`, 곧 요약하면 null (마지막 요약 틱 기준, `ArticleSummaryUsageBoard`, #252).
  요약 대기열은 긴급·KEV·CVSS 9.0 이상·HEADLINE > NOTABLE > 나머지, 같은 순위 안 최신순이다. 하루 호출 상한 중 `SUMMARY_HIGH_PRIORITY_RESERVE_PERCENT`(기본 20%)는 첫 순위 기사 몫으로 남긴다.
- 제목 번역은 한글로만 쓴다 (`ArticleTitleAnalysisPrompt` 지시). 원문에 없는 한자가 섞이면(`ArticleTitleAnalysisPolicy.findHanjaNotInOriginal`) 그 건만 묶어 고쳐 쓰기를 1번 부르고(`TranslatedTitleRepairPrompt`, 호출 기록 `TITLE_TRANSLATION_REPAIR`), 그래도 남으면 번역을 버려 원문 제목으로 보인다 (#87).
- 취약점 기록 제목(NVD `CVE-…: 설명`, GHSA `패키지: 결함`)은 번역하지 않고 제품 + 결함 종류만 45자 안팎으로 쓴다. CVE 번호(배지·확인된 정보에 있음)·경로·함수명은 빼고 버전은 원문에 있을 때만 (`ArticleTitleAnalysisPrompt.VULNERABILITY_RECORD_TITLE_RULES`, 고쳐 쓰기 지시도 같은 원본, #123). 이미 저장된 제목은 다시 쓰지 않는다.

## 공통 검토 큐 (#168) · 검색 실패 검색어 (#166)

설계: [docs/superpowers/specs/2026-11-29-review-queue-foundation-design.md](../docs/superpowers/specs/2026-11-29-review-queue-foundation-design.md)

- 자동으로 찾은 후보(분류 후보, 검색 실패 검색어, 앞으로 보도 묶음·출처 이상·요약 품질·알림 오탐)는 모두 `review_*` 표 하나로 쌓는다. 새 큐가 자기 표·상태 enum 을 만들면 규칙 테스트(`docs/architecture/rules/review-*`)가 막는다.
- 새 큐 붙이기: (1) 마이그레이션으로 `review_kind` 행 (이름·근거 이름·단위·추천 기준·무시 기한·근거 보관·전용 화면) (2) 감지 지점에서 `ReviewItemRecorder.record(new ReviewSignal(종류, 대상 키, 표기, 나온 곳, ReviewEvidence.ofArticle(id) 또는 ofCount(키, 예시, 횟수)))` (3) `@Component ReviewKindHandler` (동작 목록 + 실행). 대기 확인·잠금·무시 기한·처리 기록·감사·관리자 표는 공통이 한다.
- 관리자: `/admin/reviews` (종류별 대기·추천 + 처리 기록, 대시보드 신호), `/admin/reviews/{kind}` (전용 화면 없는 종류), 처리 POST 는 `/admin/reviews/items/{id}/actions/{code}` 한 곳 (`returnTo` 는 `/admin/` 아래만).
- #144 `catalog_proposal` 은 V0.17.0 이 `review_*` 로 옮겼다 (id 그대로). 배포 전환 중 이전 서버가 쓰는 값은 트리거가 `review_*` 에 더한다. 이전 표·트리거는 다음 배포에서 지운다.
- 검색 API `previousQuery`(선택): 앱이 30초 안 이어 찾을 때 앞 검색어. 검색어는 메모리에서 세고 1분마다 `search_query_daily`(서울 날짜 + 정규화 키, 기기·IP·시각 없음)에 더한다. 메일·전화번호·IP 꼴 검색어는 세지 않는다. 0건·바로 다시 검색은 `SEARCH_MISS` 큐 근거, 보관 기간은 그 종류의 근거 보관 기간(90일) 한 곳.
- 검색 글자 일치는 검색어가 카탈로그 제품·분야를 가리키면(`CatalogEntry.isNamedAs`) 그 code 기사와 항목 이름·강한 낱말도 찾는다. 별칭 원본은 분류 카탈로그 `match_terms` 하나다.

## AI 브리핑 품질 자동 점검 (#164)

설계: [docs/superpowers/specs/2026-11-30-brief-quality-check-design.md](../docs/superpowers/specs/2026-11-30-brief-quality-check-design.md)

- 점검은 규칙만 쓴다 (AI 호출 없음, `BriefQualityPolicy`): 원문 제목 + 원문 글 + 사실 값 + CVE·CVSS 열과 대조해 원문에 없는 버전·숫자·CVE 번호·영향 대상 이름, 사실 값과 다른 CVSS 점수, 원문에 없는 한자·가나, 너무 짧은 무슨 일(30자 미만), 일반 문구를 의심으로 본다. 원문 글이 없으면 원문 글이 필요 없는 3개(CVSS·짧음·일반 문구)만 (`FACTS_ONLY`).
- 시점 2개: 새 브리핑 저장 커밋 뒤(`ArticleSummaryResultRecorder` > `BriefQualityCheckService.checkSavedBrief`, 저장할 때 쓴 원문 글로, 실패는 로그만) + 관리자 일괄 점검(`/admin/briefings/quality`, 원문 글 다시 받기, 하루 상한 `BRIEF_QUALITY_DAILY_CHECK_LIMIT` 기본 200). 데일리시큐는 게시자 요약만 다시 받아서 일괄 점검에서는 사실 값만 대조한다.
- 의심 브리핑은 공통 검토 큐 종류 `BRIEF_QUALITY` (대상 키 `article:{id}:{브리핑 해시}`, 의심 값 1개 = 근거 1개). 처리 3개: 다시 쓰기(원문 글 다시 받아 대기, 새 브리핑은 다시 점검), 숨기고 원문 링크만(`summary_hidden_at`, 앱·공유·알림은 요약 없음과 같음), 문제 없음. 그 사이 브리핑이 바뀌면 다시 쓰기·숨기기는 `ARTICLE_BRIEF_CHANGED`.
- 점검 기록은 `brief_quality_check` (출처별 주별 의심률), 지금 브리핑의 점검 시각은 `article.summary_quality_checked_at` (새 브리핑이면 비움).

## 외부 연동 설정 (환경변수 또는 운영 설정 파일)

값이 비어 있으면 그 기능만 건너뛰고 서버 기동·수집·조회는 그대로 동작한다. 값은 커밋·로그에 남기지 않는다.
비밀값은 운영 설정 파일(`application-prod.yml`) 한 곳의 `secbrief.*` 키로만 넣는다. 파일 전체가 Secret `APPLICATION_PROD_YML` 이고, 배포 워크플로는 값을 따로 환경변수로 넘기지 않는다(비밀이 아닌 스위치 `BROADENED_DIGEST_ENABLED` 만 예외).

아침 요약 넓히기 끄기(#410): 레포 Actions 변수 `BROADENED_DIGEST_ENABLED` 를 `false` 로 > `PROJECT-SPRING-SYNOLOGY-CICD` 를 deploy 브랜치에서 수동 실행(`rollback_image_tag` 에 지금 이미지 태그를 넣으면 빌드 없이 교체). 다시 켜기는 변수를 지우고 같은 방법.

| 기능 | 설정 키 (`secbrief.`) | 환경변수 | 비어 있을 때 |
|---|---|---|---|
| 수집 | `collect.enabled` | `COLLECT_ENABLED` | 켜짐 (`false` 면 수집 안 함) |
| AI 처리 (제목 분석) | `ai.enabled` | `AI_ENABLED` | 켜짐 (`false` 면 AI 처리 안 함, 원문 제목·general 로 표시) |
| 설정 저장소 비밀값 암호화 | `secret.master-key` (임의의 긴 문자열) | `SECBRIEF_SECRET_MASTER_KEY` | 서버는 뜨고 비밀 설정(관리자 화면의 AI 키) 저장만 거부, 저장해 둔 비밀값은 읽지 못함 |
| AI 제공자 선택 | `ai.provider` (`anthropic`, `openai`, `google`, `ollama`, 쉼표로 우선순위) | `AI_PROVIDER` | `anthropic` (모르는 값이면 경고 로그만 남기고 AI 처리 건너뜀). 설정 저장소 `AI_PROVIDER_PRIORITY` 가 있으면 그 값이 우선 |
| AI (Anthropic) | `ai.anthropic-api-key`(쉼표로 여러 개), `ai.model`(기본 `claude-haiku-5-5`, 환경변수 없음) | `ANTHROPIC_API_KEY` | AI 처리 건너뜀 (원문 제목으로 표시). 관리자 화면에 켜진 키가 있으면 그 키를 쓰고, 없을 때만 이 값을 씀 |
| AI (OpenAI) | `ai.openai.base-url`(기본 `https://api.openai.com`, 환경변수 없음). 키·모델은 관리자 화면에서만 넣음 (설정 저장소 `OPENAI_API_KEYS`, `OPENAI_MODEL`) | 없음 | 켜진 키가 없으면 이 제공자를 건너뜀 (다음 순위 제공자로) |
| AI (Google Gemini) | `ai.google.base-url`(기본 `https://generativelanguage.googleapis.com`, 환경변수 없음). 키·모델은 관리자 화면에서만 넣음 (설정 저장소 `GOOGLE_API_KEYS`, `GOOGLE_MODEL`) | 없음 | 켜진 키가 없으면 이 제공자를 건너뜀 (다음 순위 제공자로) |
| AI (Ollama) | `ai.ollama.base-url`, `ai.ollama.model`, `ai.ollama.api-key`(선택) | `OLLAMA_BASE_URL`, `OLLAMA_MODEL`, `OLLAMA_API_KEY` | AI 처리 건너뜀 |
| 기사 요약 (앱 안 상세) | `summary.enabled`, `summary.daily-limit`(기본 1000, 고쳐 쓰기 포함 호출 수) + `ai.*` 제공자·모델 재사용 | `SUMMARY_ENABLED`, `SUMMARY_DAILY_LIMIT` | 켜짐 (AI 제공자 미설정이면 요약 건너뜀, 상세는 제목·사실 값·원문 링크로 열림) |
| 긴급 알림 | `push.enabled`, `push.expo.access-token`(선택), `push.expo.experience-id`(선택), `push.expo.base-url`(기본 `https://exp.host`, 환경변수 없음) | `PUSH_ENABLED`, `EXPO_ACCESS_TOKEN`, `EXPO_EXPERIENCE_ID` | 켜짐 (등록 기기가 없으면 보내지 않음) |
| 기사 이미지 처리 | `image.enabled` | `IMAGE_ENABLED` | 켜짐 (`false` 면 내려받기·저장 안 함, 저장소 미설정이면 건너뜀) |
| 기사 이미지 저장소 (MinIO) | `image-storage.endpoint`, `image-storage.access-key`, `image-storage.secret-key`, `image-storage.bucket`(기본 `secbrief`) | `MINIO_ENDPOINT`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `MINIO_BUCKET` | 이미지 처리 건너뜀 (앱은 기본 그림 표시) |
| 제목 임베딩·의미 검색 (Ollama) | `embedding.enabled`, `embedding.ollama.model`, `embedding.minimum-similarity`(기본 0.5, 환경변수 없음) + `ai.ollama.base-url`·`ai.ollama.api-key` 재사용 | `EMBEDDING_ENABLED`, `OLLAMA_EMBEDDING_MODEL` | 임베딩 건너뜀 (검색은 글자 일치로 동작) |

주기·처리량 키는 환경변수가 없어 설정 파일로만 바꾼다. 기본값의 원본은 `SB-Web/src/main/resources/application.yml` 이다.

| 기능 | 설정 키 (`secbrief.`) | 기본값 (표 순서대로) |
|---|---|---|
| 수집 | `collect.tick-milliseconds`, `collect.initial-delay-milliseconds` | 60초, 30초 (실제 수집 주기는 출처별 `interval_minutes`) |
| AI 처리 | `ai.batch-size`, `ai.request-batch-size`, `ai.tick-milliseconds`, `ai.initial-delay-milliseconds` | 20건, 10건, 5분, 90초 |
| 기사 요약 | `summary.batch-size`, `summary.tick-budget-seconds`, `summary.tick-milliseconds`, `summary.initial-delay-milliseconds` | 10건, 90초, 3분, 210초 |
| 브리핑 없는 지난 기사 다시 요약 (#77, 기본 꺼짐: 밀린 건은 로컬 도구로) | `summary-refetch.enabled`, `summary-refetch.batch-size`, `summary-refetch.daily-article-limit`, `summary-refetch.tick-milliseconds`, `summary-refetch.initial-delay-milliseconds` | 꺼짐, 5건, 하루 20건, 1시간, 10분 ([backfill.md](../docs/summary-harness/backfill.md) 4장) |
| 출처 호출 (수집·지표·다시 받기 공통 `FeedHttpClient`) | `feed-http.prefer-ipv4` | 켜짐 (IPv4 먼저, 주소가 여러 개면 연결 실패 시 다음 주소로. 로컬 도구는 `--prefer-ipv4`) |
| 기사 이미지 처리 | `image.batch-size`, `image.tick-budget-seconds`, `image.tick-milliseconds`, `image.initial-delay-milliseconds` | 20건, 60초, 2분, 150초 |
| 제목 임베딩 | `embedding.batch-size`, `embedding.request-batch-size`, `embedding.tick-milliseconds`, `embedding.initial-delay-milliseconds` | 100건, 25건, 5분, 210초 |
| 긴급 알림 (방해 금지 보류분 발송도 같은 틱) | `push.alert-tick-milliseconds`, `push.alert-initial-delay-milliseconds`, `push.receipt-tick-milliseconds`, `push.receipt-initial-delay-milliseconds` | 5분, 2분, 15분, 3분 |
| 알림함 보관 정리 | `notification.retention-enabled`, `notification.retention-tick-milliseconds`, `notification.retention-initial-delay-milliseconds` | 켜짐, 6시간, 10분 (알림·아침 요약 기록 30일 보관, 공지사항은 지우지 않음) |
| 기사 분류 (백필·다시 분류·AI 대기 초과) | `classification.enabled`(`CLASSIFICATION_ENABLED`), `classification.tick-milliseconds`, `classification.batches-per-tick`, `classification.initial-delay-milliseconds` | 켜짐, 1분, 10번(x200건), 45초 |
| KISA 지난 글 채우기 | `collect.kisa-backfill-tick-milliseconds`, `collect.kisa-backfill-initial-delay-milliseconds` | 6시간, 3분 (`collect.enabled=false` 면 함께 꺼짐) |
| KISA 새 글 본문을 요약 입력으로 (#57) | `collect.kisa-page-text-enabled` | 켜짐 (`false` 면 KISA 글은 요약 입력 없이 저장) |
| 원문 변경 추적 (NVD 수정분 대조, EPSS, #153) | `source-change.enabled`, `source-change.tick-milliseconds`, `source-change.initial-delay-milliseconds`, `source-change.epss-tick-milliseconds`, `source-change.epss-initial-delay-milliseconds`, `source-change.epss-base-url` | 켜짐, 2시간, 4분, 1시간(12시간에 1번), 6분, `https://api.first.org/data/v1/epss` |
| 경보단계 (해외 지표 읽기, 지난 경보단계 글 긴급 해제) | `alert-level.enabled`, `alert-level.tick-milliseconds`, `alert-level.initial-delay-milliseconds` | 켜짐, 1시간, 20초 |
| 이상 감지 (#167) | `health.enabled`, `health.tick-milliseconds`, `health.initial-delay-milliseconds`, `operator-alert.web-push.allowed-endpoint-host-suffixes`, `operator-alert.web-push.subject` | 켜짐, 10분, 5분, 푸시 서비스 4곳(FCM·Mozilla·WNS·Apple), 서비스 안내 주소 |

## 알림함 · 공지사항 · 방해 금지 시간 (#70)

| API (인증 없음) | 응답 `data` |
|---|---|
| `GET /api/v1/notifications?kind=ALERT\|NOTICE&cursor=&size=` | `{items, nextCursor}` (ALERT 최신순, NOTICE 고정 먼저 > 최신순, size 기본 20 · 최대 50). 항목마다 `highlight {leadSubjectName, leadOneLine, maximumCvssScore, hasExploitedArticle}` (공지는 null, 저장 없이 묶인 기사에서 계산해 기존 기록도 같음, 이름은 카탈로그 제품 > AI 제목 이름 > GitHub 패키지, #124). 상세도 같은 `highlight` |
| `GET /api/v1/notifications/latest` | `{latestAlertId, latestNoticeId}` (앱 알림 점, 이용 집계에서 뺌) |
| `GET /api/v1/notifications/{id}` | 상세: 본문 전체, `linkUrl`(공지), `articleSections[{alertCategory, articles}]`(긴급 알림, 종류 순서 KEV > KISA_URGENT > CRITICAL_CVE), `articleGuides`(기사별 대응 안내 요약, #71) |
| `PUT /api/v1/push-devices` | 요청에 `quietHours {isEnabled, startTime "HH:mm", endTime, timeZone}` 선택 (없으면 저장값 유지), 응답에 `quietHours` 항상 (알림을 모두 꺼 기기를 지울 때도 `quietHours`·`digest` 는 요청 값 > 지운 행의 값 > 기본값, 관심 기술은 없음, #119) |

- 긴급 알림 틱마다 알릴 기사 전체를 알림함 기록(`notification` kind ALERT + `notification_article`) 1건으로 남기고, 그 번호를 푸시 data 에 싣는다. 발송이 전부 실패하면 기록을 지우고 기사를 대기로 남긴다.
- 푸시 data 키 원본은 `NotificationPushData` 다: `notificationId`, `notificationKind`(`ALERT`·`NOTICE`·`QUIET_HOURS_DIGEST`, 알림함 기록 없는 `ACCOUNT_DELETION_NOTICE` #299), `articleId`(기사 1건 알림만), `targetTab`(이전 앱용, 항상), `targetScreen`(KISA 경보단계 글 1건 알림만 `alertLevel`, 방해 금지 보류분은 보낼 때 다시 판정, #87). 앱 `toNotificationTargetRoute` 와 함께 바꾼다.
- 방해 금지 시간은 기기 시간대 기준 `[시작, 끝)`, 끝이 이르면 자정을 넘긴다. 켰을 때 시작 == 끝은 `QUIET_HOURS_SAME_TIME`, 모르는 시간대는 `INVALID_TIME_ZONE`. 기존·새 기기 모두 기본 꺼짐.
- 방해 금지 시간이면 그 기기가 받을 글을 `push_device_held_push` 에 보류하고 (KEV 도 예외 없음), 끝난 뒤 첫 알림 틱에 1건이면 그대로, 여러 건이면 모음 1건을 보낸다. 실패하면 보류분을 남긴다.
- 공지사항은 관리자 화면(`/admin/notices`)에서 쓰고, 올릴 때 "푸시도 보내기"를 고르면 알림을 켠 기기 전체에 보낸다 (방해 금지면 보류). 고칠 때는 다시 보내지 않는다. 발송 기록 화면은 `/admin/alerts`.

## 알림 받은 기기 수 (#148) · 알림 피드백과 관심 기술 오탐 (#165)

설계: [docs/superpowers/specs/2026-11-30-notification-feedback-and-delivery-counts-design.md](../docs/superpowers/specs/2026-11-30-notification-feedback-and-delivery-counts-design.md)

| API (인증 없음) | 응답 `data` |
|---|---|
| `GET /api/v1/notification-feedback/reasons` | `{reasons[{code, label}]}` (`notification_feedback_reason` 켜진 행, 순서 그대로) |
| `POST /api/v1/notifications/{id}/feedback` | 요청 `{kind HELPFUL\|NOT_RELEVANT, reasonCode(관련 없어요 필수), pushToken(선택), articleId(선택)}` > `{kind, reasonCode, interestLinks[{kind, code, name, isSubscribed}], alertCategories[]}`. 없는 기록 404, 공지 `INVALID_REQUEST`, 모르는 사유 `NOTIFICATION_FEEDBACK_REASON_NOT_FOUND` |

- 받은 기기 수: `notification.target/accepted/failed/unregistered_device_count`. 발송 경로 4곳(긴급 알림·공지·방해 금지 보류분·아침 요약)이 `NotificationDeliveryTally` > `PushDeliveryRecorder.addDeliveryCounts` 한 곳으로 더한다. 대상 = 받음 + 실패 + 무효 + 지금 보류 중 (보류분은 보낼 때 받음·무효만 더하고, 보류분 실패는 다시 보내 세지 않음). 관리자 알림 기록 표·상세에 받은 기기와 누름률(누름 ÷ 받은 기기).
- 피드백은 기기·알림 1쌍에 1행(`notification_feedback.push_device_id`, 토큰·IP 없음, 다시 누르면 바뀜). 토큰이 없으면 건수만 남긴다.
- 관심 기술 연결 = 관심 기술로 보낸 기사(`notification_article.alert_category = INTEREST`) x 기기 관심 기술 (`AlertRoutingPolicy.findMatchedInterests`, 알림 판정과 같은 규칙). 앱은 응답의 연결을 `PUT /api/v1/push-devices/interest` 로 끈다.
- 오탐 신호 사유(`is_mismatch_signal`)를 그 기기가 처음 내면 연결마다 공통 검토 큐 `ALERT_MISMATCH` 근거(대상 키 `{종류}:{code}:article:{번호}`, 근거 = 사유별 횟수). 처리(`AlertMismatchReviewKindHandler`): 별칭 빼기(분류 낱말에서 빼고 그 기사 다시 분류) · 기사에서 태그 빼기 · 무시(30일).

## 공지 모달 · 이미지 · 버튼 (#130)

공지 1건의 표시 설정은 `notice_display` 1행이다 (V0.10.4). 행이 없는 공지(배포 전환 중 이전 서버가 올림)는 `NoticeDisplay.defaultsFor` 값(모달 꺼짐)으로 읽고, 고칠 때 행을 만든다.

| API (인증 없음) | 응답 |
|---|---|
| `GET /api/v1/notices/modal?platform=IOS\|ANDROID` | `{notices[{id, contentVersion, title, body, image{path, width, height, altText}, callToAction{kind, label, target}, displayEndsAt}]}` 켜짐·기간 [시작, 끝) 안·대상(ALL + 그 플랫폼, 그 밖은 ALL 만) > 우선순위 큰 순 > 최신, 최대 5건, `no-store` |
| `GET /api/v1/notices/{id}/image` | 줄인 JPEG, 1년 캐시 (주소의 `?v=` 가 올릴 때마다 바뀜, 경로 원본 `NoticeImagePaths`) |
| `POST /api/v1/notices/{id}/modal-events` | `{event: SHOWN\|CLOSED\|SNOOZED\|CTA_TAPPED}` 횟수 +1 (기기 정보 없음) |
| `GET /api/v1/notifications/{id}` (NOTICE) | `image`, `callToAction` 추가. 웹 주소 버튼은 `linkUrl` 에도 같은 값 (이전 앱 빌드의 "자세히 보기") |

- 버튼: 앱 화면(`notice_display.cta_app_route`, 규칙 `NoticeAppRoutePolicy`: 화면 9개 = 앱 `APP_ROUTES` + `/articles/{번호}`·`/notices/{번호}` + 쿼리) 또는 웹 주소(`notification.link_url`, http·https). 글자를 비우면 응답은 "자세히 보기".
- 노출 시작(`display_starts_at`)은 공개 시점이다: 그 전에는 모달뿐 아니라 알림함 목록·최근 번호(`/latest`)·상세도 숨긴다 (상세는 RESOURCE_NOT_FOUND, 모달을 켜지 않아도 같음). 비우면 바로. 예약 공지는 푸시를 함께 보낼 수 없다 (`NOTICE_PUSH_SCHEDULED`). 목록 순서는 올린 시각 그대로다.
- 내용 판(`content_version`): 관리자가 고칠 때 "다시 보여 주기"를 켜면 +1. 앱 "일주일간 보지 않기"는 번호+판 기준이라 다시 보인다.
- 이미지: 관리자 업로드 > 5MB·내용 판정(JPEG·PNG·WebP·GIF) > 긴 변 1200px JPEG(메타데이터 제거, 투명은 흰색) > 긴 변 300px 미만 거부 > MinIO `notices/yyyy/MM/{uuid}.jpg`. DB 저장보다 먼저 올리고 DB 가 실패하면 지운다.
- 밀려난 이미지(공지 삭제·교체·빼기)는 같은 트랜잭션에 `notice_image_orphan` 으로 남기고 커밋 뒤 저장소에서 지운다. 실패하면 행이 남아 `/admin/notices` 의 "남은 이미지 정리"로 다시 지운다.
- 관리자 `/admin/notices`: 노출 상태 필터(전체·노출 중·예약·종료·알림함만, 쪽 20행), 행마다 모달 집계·모달 내리기(모달만 끔). `/admin/notices/new`·`/{id}/edit` 는 모달·이미지·버튼 입력과 모달·상세 미리보기(밝게·어둡게).
- 업로드 상한 `spring.servlet.multipart` 20MB 는 판정 상한(5MB)보다 넉넉히 둔다 (넘으면 CSRF 토큰을 읽기 전에 버려져 403).

## 분류 태그 · 관심 기술 알림 · 아침 요약 (#93, #97)

설계: [docs/superpowers/specs/2026-11-27-interest-alerts-tag-catalog-design.md](../docs/superpowers/specs/2026-11-27-interest-alerts-tag-catalog-design.md)

- 기술 분야·생태계·제품·인기 묶음은 **DB `catalog_tag` 가 단일 원본**이다 (V0.9.1 시드, 관리자 화면 `/admin/catalog-tags` 에서 추가·이름·순서·숨김·분류 낱말). Java·앱에 목록을 두지 않는다. 기사·기기는 `code` 만 저장한다.
- 스냅샷은 `TagCatalogProvider` 한 곳 (30초마다, 관리자 변경 즉시). 분류·AI 분야 선택지·API·관심 판정이 모두 이 스냅샷을 쓴다.
- 분류(`ArticleClassifier`): 사실 값의 CPE 제조사·제품(NVD `영향 제품`) > KEV 제조사·제품 > GitHub 패키지 > 제목 속 이름 > 제목 순서로 제품 사전(가장 긴 낱말) > 분야 낱말(강한 > `~` 약한) > AI 분야 > `other`. 생태계는 GitHub 권고 ecosystem 원문 값. KISA 경보단계·보고서는 분류하지 않음.
- AI 분야는 제목 분석 호출의 스키마 `field`(카탈로그 code enum 또는 null)로 받는다 (추가 호출 없음). AI 결과 기록 때 바로 분류한다.
- 주요(`ArticleNotablePolicy`): KEV, 널리 쓰는 제품, CVSS 9.0 이상 + AI 판단 끝 + 일반 아님, 헤드라인.
- 분류 틱(`ArticleClassificationScheduler`)이 `classified_at is null` 행을 분류한다: 배포 뒤 기존 행 백필, AI 대기 60분 초과, 관리자 "기사 전체 다시 분류". 규칙으로 분야를 못 정한 예전 AI 완료 행만 AI 대기로 1번 돌린다. 로그 `[article classify] classified : targets=…, byProduct=…, byKeyword=…, byAi=…, other=…, aiRequested=…`.

| API (인증 없음) | 응답 `data` |
|---|---|
| `GET /api/v1/catalog/tags` | `{version, tags[{kind, code, name, shortName, groupCode, fieldCode, displayOrder, isWidelyUsed}]}`, `ETag` = 판, `If-None-Match` 같으면 304 |
| `GET /api/v1/articles` 추가 조건 | `sourceCodes`, `fieldCode`, `ecosystemCode`, `isNotable`, `interestProductCodes`·`interestFieldCodes`·`interestEcosystemCodes`(하나라도), `collectedSince`, `isKev`(true 면 KEV 등재만, #128). 응답 기사에 `fieldCode`, `ecosystemCode`, `packageName`, `productCode`, `isNotable` |
| `GET /api/v1/articles/new-counts?timeZone=` | 기기 날짜 0시 이후 수집분 `{since, lastCollectedAt, totalCount, exploitedCount, kisaCount, newsCount, fieldCounts[], ecosystemCounts[], sourceCounts[]}` |
| `PUT /api/v1/push-devices` 추가 | `interests {productCodes, fieldCodes, ecosystemCodes}`, `digest {deliveryMode IMMEDIATE\|DIGEST, digestTime}` (없으면 저장값 유지, 카탈로그에 없는 code 는 빠짐). `interests` 가 없는 요청(0.10 미만 앱)이 세 종류를 모두 보내면 `CRITICAL_CVE` 만 빼고 저장 (`PushDeviceService.isOldAppDefaultCategoryRequest`, 같은 조건으로 기존 기기를 V0.10.2 가 1회 끔, #124) |
| `PUT /api/v1/push-devices/interest` (#128) | 요청 `{pushToken, platform, kind PRODUCT\|FIELD\|ECOSYSTEM, code, isSubscribed}`: 관심 기술 1개만 켜고 끔 (나머지 유지). 응답은 `PUT /api/v1/push-devices` 와 같은 모양. 켤 때 카탈로그에 없는 code 는 `INTEREST_TAG_NOT_FOUND`(404), 없는 기기는 새로 만듦. 끌 때는 없는 code 도 받고, 받을 알림이 없어지면 기기 삭제(#119 규칙) |
| `POST /api/v1/push-devices/alert-estimate` | 어제(기기 날짜) 수집분을 지금 규칙으로: `{date, immediatePushCount, immediateArticleCount, digestArticleCount, digestPushCount, currentPushCount}` |
| `GET /api/v1/notifications/{id}` (DIGEST) | `digest {articleCount, notableArticles, fieldSections[{fieldCode, articles}]}` |

- 응답 모양은 앱과 함께 쓰는 예시 `SB-Web/src/test/resources/contract/*.json` 과 같아야 한다 (`InterestApiContractTest`, 앱 `api-shape-contract.test.ts`).
- 알림 판정(`AlertRoutingPolicy` 한 곳): 악용 중(KEV 켬) > KISA 긴급(켬) > 관심 일치(제품은 전부, 분야·생태계는 주요만 / 긴급이면 바로, 아니면 받는 방식) > 그 밖의 고위험(`CRITICAL_CVE` 켬) > 안 알림. 뉴스는 관심 알림에 넣지 않는다. 아침 요약 넓히기(#410, `secbrief.push.broadened-digest-enabled` 기본 켬): 요약 받는 기기는 긴급 아닌 분야·생태계 일치 글을 주요 아니어도 요약에 넣고(바로 알림은 그대로), 요약 1건은 30건까지(악용 중 > 주요 > 관심 제품 > 최신, 나머지는 "외 N건"으로 처리 끝), 담을 글이 없는 제품 관심 기기는 그 분야 주요 글 1건(`ProductDigestFallback`: 요약 시각 직전 24시간 수집·요약 시각까지 판정된 글, 받은 글·같은 사건 제외).
- 알림 후보는 AI 판단이 끝나 분류된 기사만 (#97). 수집 후 60분(`Article.AI_JUDGEMENT_HOLD_DURATION`)이 지나면 규칙만으로: 고위험은 널리 쓰는 제품일 때만 알린다.
- `urgent_notified_at` 은 알림 처리 시각이다 (긴급 아님도 관심 판정을 거침, 알리지 않은 기사도 처리 표시). 실제로 보낸 기사는 알림함 기록(`notification_article`)으로 본다.
- 공통 알림 기록은 지금처럼 알림함 목록에 보인다. 관심만 맞은 여러 건 알림·아침 요약은 기기 전용 기록(`notification.push_device_id`)이라 목록에 보이지 않고 푸시로만 연다.
- 아침 요약: 대기분(`push_device_digest_item`, 48시간 보관)을 요약 시각의 알림 틱에 1건, 하루 1번. 요약 시각이 방해 금지 안이면 끝날 때 (자정·주를 넘겨도 같은 회차). 놓친 회차는 `ScheduledDelivery.MAXIMUM_LATE_SEND_DELAY`(1시간) 안에서만 늦게 보내고, 회차 시각 뒤에 들어온 글은 다음 회차. 논문 묶음도 같은 규칙.

## 공유 링크 · 앱 링크 (#94, #126)

앱 공유 버튼은 `https://api.secbrief.suhsaechan.kr/a/{articleId}` 를 보낸다. 경로는 `web.share.SharePaths`, 값은 `secbrief.share-link`(application.yml: 공개 주소, 앱 스킴, Apple 팀 ID·번들·App Store ID, Android 패키지·서명 SHA-256 지문, 개인정보처리방침·이용약관 주소 = 앱 `support-links.ts` 와 같은 값)가 단일 원본이다.

| 경로 (인증 없음) | 응답 |
|---|---|
| `GET /a/{articleId}` | 앱 유도 화면 HTML: 히어로 + 기사 맛보기(분야·CVSS·악용 중 배지, 한국어 제목, 한 줄 결론, 출처·게시일) + 앱에서 열기·스토어 2곳 + 앱 기능 3개, OG·Twitter 메타(`summary_large_image`). 원문 제목·무슨 일·원문 링크는 싣지 않음(`ArticleSharePreview` 에 값 없음). 없는·숫자 아닌 id 는 같은 모양 404(`RESOURCE_NOT_FOUND`, 자동 열기 없음). 캐시 5분 (404 는 1분), `Vary: User-Agent` |
| `GET /a/{articleId}/og.png` | 링크 미리보기 그림 1200x630 PNG (`ShareOgImageRenderer`). 캐시 1시간 + ETag(같으면 304). 없는 기사는 기본 그림으로 404, 그리기 실패는 기본 그림 |
| `GET /share/og-default.png` | 기사 없는 기본 미리보기 그림 (404 화면·그림 실패 대체) |
| `GET /.well-known/apple-app-site-association` | iOS 유니버설 링크 JSON (`/a/*`), 캐시 1시간 |
| `GET /.well-known/assetlinks.json` | Android 앱 링크 JSON (Play 앱 서명 키 + 업로드 키 지문), 캐시 1시간 |
| `GET /share/app-icon.png` | 앱 아이콘 (파비콘·화면 아이콘), 캐시 7일 |

- 기기별 앱 열기 (`ShareVisitor`, User-Agent 낱말 판별 `InAppBrowser`): Android 는 `intent://articles/{id}#Intent;scheme=secbrief;package=...;S.browser_fallback_url=<Play>;end` 자동 시도, iOS 앱 안 브라우저(카카오톡·인스타그램·페이스북·라인·네이버)는 `secbrief://articles/{id}` 자동 시도 후 1.5초 뒤 화면이 보이면 App Store 버튼 강조(스토어 자동 이동 없음), iOS Safari 는 자동 시도 없음(유니버설 링크·스마트 앱 배너 담당), 데스크톱은 앱 열기 버튼 대신 휴대폰 안내. 자동 시도는 기사·탭마다 1번(sessionStorage).
- 버튼 누름 기록: 앱에서 열기 `OPEN_APP`, 스토어 `STORE` 를 `navigator.sendBeacon(SharePaths.SHARE_EVENTS + '?type=...')` 로 보냄. 받는 쪽(#129)이 없거나 실패해도 화면 동작은 그대로.
- 기사 본문은 싣지 않는다 (한 줄 결론만). 템플릿은 `templates/share/`, 색 값을 직접 쓰지 않는다 (`ShareTemplateRuleTest`). 미리보기 그림에 기사 대표 이미지를 쓰지 않는다 (대비·제3자 사진 재배포).
- 빌드 때 레포 원본에서 복사한다 (`SB-Web/build.gradle` processResources): `brand/brand-colors.json` > `share/brand-colors.json`, `mobile/assets/images/icon.png` > `static/share/app-icon.png`, `brand/fonts/source/Pretendard-{Bold,Medium}.ttf`·`Pretendard-OFL.txt`(원본, 앱은 서브셋) > `share/fonts/` (운영 이미지 temurin alpine 에 한글 글꼴 없음, OFL 1.1 라이선스 함께). 사본을 커밋하지 않는다.
- Play 서명 키를 바꾸거나 업로드 키를 재설정하면 지문 목록도 바꾼다 (Play Console > 앱 무결성 > 앱 서명).

## 원문 변경 추적 (#153)

설계: [docs/superpowers/specs/2026-11-29-source-change-tracking-design.md](../docs/superpowers/specs/2026-11-29-source-change-tracking-design.md)

- NVD 변경 추적 틱(`NvdChangeTrackService`, AI 없음): 직전 성공 범위 끝 - 1시간 ~ 지금을 마지막 수정일(`lastModStartDate`)로, 성공 기록이 없거나 120일 넘었으면 가장 오래된 NVD 기사 게시일 - 1일 ~ 지금을 게시일로 읽는다. 요청 간격은 수집기와 같은 `NvdRequestThrottle` 빈 하나.
- 대상은 링크 원본이 NVD 인 기사만 (`NvdRecordChangePolicy`): 사실 값 6개(CVSS 점수·버전·벡터, 심각도, CWE, 영향 제품)는 NVD 값으로 바꾸고 빠진 라벨은 기존 유지, 점수가 없으면 기존 점수 유지, 점수가 내려가도 긴급 표시는 그대로. 이력은 `article_change` (사실 값이 없던 예전 행의 첫 채우기는 `is_backfill`, 화면에 안 보임).
- 브리핑은 요약 입력(정규화한 NVD 설명)이 바뀔 때만 다시 쓴다: 해시(`SummaryInputHash`, 공백 정리 SHA-256)가 같으면 건너뜀, 해시 없는 예전 행은 같은 규칙으로 만든 제목 비교. 브리핑이 있으면 지우지 않고 `summary_refresh_requested_at` 만 (상태 DONE 유지), 마지막 변경 6시간 뒤 · 하루 `SUMMARY_REFRESH_DAILY_LIMIT`(기본 20) · 요약 하루 상한 안에서 새 기사 요약 다음에, 실패하면 1번으로 끝.
- Rejected: `withdrawn_at` + 알림 처리 표시, 목록·검색·홈에서 뺌, 상세는 열림 (`isWithdrawn`).
- 게시 뒤 9.0 이상이 된 CVE (30일 안 게시)는 수집 저장 경로(`ArticleCollectService.saveCollectedArticles`)로 새 기사. 새 알림 경로는 없다 (KEV 등재·새 기사의 기존 규칙만).
- EPSS: 12시간에 1번, CVE 있는 기사(철회 제외) 100건씩 FIRST API, 원문 값 그대로 `epss_*` 열.
- 관리자: `/admin/source-changes`, AI 브리핑 화면 "원문 변경 다시 쓰기 대기", 대시보드 확인할 일(NVD 추적 실패·6시간 넘게 성공 없음). 실행 기록은 `source_change_check`.

| 응답 | 추가 필드 |
|---|---|
| 기사 (`ArticleResponse`) | `sourceChangedAt`, `isWithdrawn` |
| 상세 (`GET /api/v1/articles/{id}`) | `changes[{kind, label, previousValue, currentValue, detectedAt}]`(최근 10건), `isBriefRefreshPending`, `epss{score, percentile, scoredOn, sourceUrl}` |

## 대응 모아보기 (#71)

같은 취약점을 다룬 공개 자료를 기사 상세와 알림 상세에 붙인다. 기준 값·구역 판정은 `ResponseGuidePolicy`, 조회 SQL 은 `ArticleRepository.findResponseGuideCandidates`, 조립은 `ResponseGuideQueryService` 한 곳이다.

| 응답 | 필드 |
|---|---|
| `GET /api/v1/articles/{id}` | `responseGuideSections[{section, totalCount, items[{article, sourceName, matchReason, matchedCveId, actionDueDate}]}]` (빈 구역은 뺌, 구역마다 5건). `relatedItems` 는 이전 앱 빌드용으로 계속 채움 |
| `GET /api/v1/notifications/{id}` | `articleGuides[{articleId, actions, officialCount, factCount, newsCount, leadOfficialItem}]` (알린 순서 앞 20건, NOTICE 는 빈 목록) |

- 구역은 출처 종류로만 정한다: ADVISORY 공식 대응(`OFFICIAL`), VULNERABILITY 확인된 취약점 정보(`FACT`), NEWS 관련 기사(`NEWS`). `KISA_ALERT_LEVEL` 은 넣지 않는다. 새 출처는 `source.kind` 만 맞으면 자동으로 들어간다.
- 같은 CVE 는 `article_cve` 표로 찾는다 (V0.10.5 트리거가 `cve_id`·제목의 CVE ID 를 채움, 정규식으로 전체를 훑지 않음). 관련 기사는 흔한 키워드(기간 기사 3%·최소 20건 이상)를 겹친 키워드로 세지 않고, GENERAL·VULNERABILITY 주제만 같은 기사로 채우지 않는다 (`RelatedArticlePolicy`, #136).
- 묶는 규칙 3개 (확실한 순): 같은 CVE(전용 열·제목, 1년) > 같은 제품 이름(소문자·문장부호 정리 후 같음, 게시일 ±14일) > KISA 보안공지 제조사 이름 = 상대 이름의 앞 낱말(±14일).
- 잘못 묶이지 않게: 행사·정책·개인정보 주제는 제품으로 묶지 않음, 양쪽 모두 CVE 가 있는데 겹치지 않으면 버림, CVE 가 있는 기사에는 다른 CVE 항목을 제품 이름만으로 붙이지 않음, 제조사 앞 낱말 일치는 KISA 보안공지에만.
- 조치 기한은 KEV 사실 값(`조치 기한`) 원문 그대로, 기사 본문은 싣지 않는다 (기사는 목록과 같은 `ArticleResponse`).

## KISA 지난 글 채우기 · 사이버위기 경보 화면 (#96)

- KISA 게시판 4곳은 RSS 가 첫 쪽 10건만 줘서, 출처마다 **한 번** 게시판 목록 쪽(`/kr/bbs/list.do`)을 넘겨 채운다: 보안공지·취약점 정보·보고서는 1년, 경보단계는 게시판 전체(69건). 이후 새 글은 주기 RSS 수집이 맡는다.
  게시판 번호·메뉴 번호·범위는 `KisaBoard` 한 곳, 끝나면 `source.backfill_completed_at` 을 채워 다시 하지 않는다 (실패한 출처는 다음 틱에 다시).
  쪽 사이 2초 쉼, 최대 200쪽, 글 페이지는 읽지 않는다 (밀린 브리핑은 로컬 도구로). 게시판은 ETag·Last-Modified 를 주지 않아 일반 GET 이다. 글 주소는 RSS link 와 같은 모양으로 만들어 원문 링크 중복 확인이 그대로 맞는다.
- 주기 RSS 수집은 KISA 게시판 4곳의 새 글(그리고 요약 입력·이미지가 아직 없는 기존 글)마다 게시글 페이지를 1번 읽어 본문 칸을 요약 입력으로 쓴다 (`KisaPageSourceTextFiller` > `SourceTextRefetcher`, 요청 사이 2초, #57).
  RSS 에 요약문이 없어서다. 본문은 요약 대기 동안만 `source_text` 에 두고 요약이 끝나면 지운다 (화면에 싣지 않음). 표는 행마다 `[머리글: 칸 | ...]` 로 넣어 제품 <-> 버전 짝을 지킨다.
  못 받은 글(첨부만 있는 보고서 등)은 입력 없이 저장하고 다음 수집에서 다시 읽는다. 로그 `[kisa page text] filled : source=…, length=…`.
  보호나라 게시글에는 공공누리 표시가 없고 바닥글은 `Copyright(C) 2023 KISA. All rights reserved.` 뿐이다 (2026-11-28 확인): 본문을 옮겨 싣지 않고 직접 쓴 브리핑과 원문 링크만 보인다.
- 경보단계 글의 긴급은 게시 후 7일까지만 (`ArticleUrgencyPolicy.KISA_ALERT_LEVEL_URGENT_DURATION`): 수집할 때 지난 글은 처음부터 긴급이 아니고, 경보단계 틱이 7일 지난 글의 긴급 표시를 푼다.
- 단계는 공지 제목에서만 읽는다 (`CyberCrisisLevelTitleParser`, 5단계 밖 이름·못 읽은 제목은 단계 null + 제목 그대로). 게시판 전체 제목 69건이 시험 자료다.
- 해외 지표 2개는 공개 피드를 1시간마다 읽어 메모리에 둔다 (`InternationalAlertIndicatorStore`): CIS MS-ISAC `https://feeds.cisecurity.org/text?keys=level,color`, SANS ISC `https://isc.sans.edu/api/infocon?json`. 실패하면 이전 값을 두고, 한 번도 못 읽었으면 `level` null 로 내려 화면은 그대로 열린다.

| API (인증 없음) | 응답 `data` |
|---|---|
| `GET /api/v1/alert-level` | `{current{level, since, articleId, title, originalUrl}, changes[{articleId, fromLevel, toLevel, direction, publishedAt, title, originalUrl}], weeklyCounts{weekStart, exploitedVulnerabilityCount, urgentArticleCount, kisaNoticeCount}, internationalIndicators[{code, level, levelStep, levelCount, checkedAt, sourceUrl}], sourceUrl}` (level: `NORMAL`·`ATTENTION`·`CAUTION`·`ALERT`·`SEVERE`, direction: `RAISED`·`LOWERED`·`KEPT`, 변경 이력 최근 20건, 경보단계 글이 없으면 `current` null) |
| `GET /api/v1/articles?isUrgent=true` | 긴급 소식만 (경보단계 화면의 이번 주 긴급 건수에서 들어옴) |

## 로그인 · 계정 (#127 #238)

설계: [docs/superpowers/specs/2026-12-01-login-and-personal-features-design.md](../docs/superpowers/specs/2026-12-01-login-and-personal-features-design.md)

- 로그인은 Firebase ID 토큰 하나(`Authorization: Bearer`, `@SignedInFirebaseUser`)예요. 공급자는 Apple·Google·카카오 3개이고, 카카오는 `POST /api/v1/auth/kakao/nonce`(1회용 nonce, 10분) > 앱 카카오 로그인(`nonce`) > `POST /api/v1/auth/kakao/firebase-token {idToken, rawNonce}` 로 카카오 ID 토큰을 Firebase 커스텀 토큰(uid `kakao:<회원번호>`, claim `provider=KAKAO`)으로 바꿔요. 이름·이메일은 저장하지 않아요.
- nonce 와 교환한 ID 토큰은 한 번만 써요(`kakao_sign_in_nonce`, `kakao_used_id_token`, SHA-256 만 저장). 카카오 로그인 API 는 접속 주소당 1분 20번(nonce·교환 합산), 좋아요는 계정당 1분 20번, 둘 다 서버 전체 600번이고 주소·계정 상한에 걸린 요청은 전체에 세지 않아요.
- 접속 주소는 `server.forward-headers-strategy: native` 로 읽어요(DSM > Traefik, 믿는 프록시는 docker 대역(172.16/12, 운영 traefik-network 192.168.32.0/20)과 loopback 만: `server.tomcat.remoteip.internal-proxies`). 컨트롤러에서 `X-Forwarded-For` 를 직접 읽지 않아요.
- 푸시 기기: 다른 계정에 연결된 기기는 로그인(`/auth/sign-in`)이 가져오지 않고, 로그인 상태의 기기 등록(`PUT /api/v1/push-devices`)은 409 `PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT` 예요. 연결이 풀린 뒤(로그아웃·계정 삭제·해제 키)에만 다른 계정에 이어져요. 계정에 연결할 때마다 해제 키(`unlinkKey`)를 새로 내주고 서버는 SHA-256 만 저장해요. 앱은 오프라인 로그아웃을 `POST /api/v1/push-devices/unlink {pushToken, unlinkKey}`(인증 없음, 주소당 1분 20번)로 마저 해요. 해제 응답은 틀린 키까지 늘 204(불일치는 로그·일별 집계). 계정에 연결된 기기에 로그인 토큰 없이 온 설정 요청(`PUT /push-devices`·`/interest`·`/paper-digest`)은 아무것도 바꾸지 않고, 다른 계정의 로그인 요청은 409예요. 설정·연결을 바꾸는 조회는 `findForUpdateByPushToken`(행 잠금)을 써요.
- 장기 미사용(2년) 삭제는 500건씩 지우고 DB advisory lock 으로 서버 1대만 돌아요. 정리 30일 전 구간에 앱을 열면 계정이 유지되고 `GET /me/state` 가 `cancelledDeletionOn`(취소된 정리 예정일)을 1번 줘요.
- 정리 예정 푸시(`AccountDeletionNoticePushService`, 알림 틱, #299)는 정리 30일 전 구간 계정의 연결 기기마다 1번이에요(`push_device.account_deletion_pushed_at` 이 계정 마지막 접속보다 이르면 다시 대상이라 따로 초기화하지 않아요). 방해 금지 시간·발송 실패는 다음 틱에 다시 보내고, 알림함 기록은 남기지 않아요. data 는 `notificationKind=ACCOUNT_DELETION_NOTICE` + `targetTab=today`, 설정 `INACTIVE_ACCOUNT_PUSH_ENABLED`(기본 켬).
- 좋아요는 로그인 필수예요. 계정 기능 전체는 설정 `ACCOUNT_FEATURES_ENABLED`(기본 꺼짐), 카카오는 `AUTH_KAKAO_ENABLED` 로 앱에서 숨겨요.
- 관심 있어요(`account_followed_article`, 계정당 100개, 넘으면 `FOLLOW_LIMIT_EXCEEDED`)는 누른 기사만 저장하고 사안은 조회 때 찾아요(같은 사건 묶음, 없으면 같은 CVE). 새 소식은 `last_checked_at` 뒤 사안에 들어온 기사 수이고 `GET /me/followed-stories` 가 열릴 때 비워요. 좋아요 목록은 `GET /me/liked-articles`(20건, `nextCursor`), 기사 상세는 유효한 토큰이면 `viewer`(저장·좋아요·관심)를 채우고, 틀리거나 만료된 토큰은 비로그인으로 열어요(`isInvalidTokenIgnored`, 공개 조회 전용).
- CVE 변경 알림(`account_cve_subscription`, 계정당 100개 `CVE_SUBSCRIPTION_LIMIT_EXCEEDED`, 기사 없는 CVE `CVE_NOT_FOUND`, 번호 형식 `CVE_ID_INVALID`)은 `PUT·DELETE /me/cve-subscriptions/{cveId}`·`GET /me/cve-subscriptions`. 새 감지기 없이 원문 변경 이력(`article_change`, #153)을 읽고, 악용 확인 등재는 `ArticleSaveService` 병합 때 `KEV_LISTED` 로 기록해요. 알림은 `article_change.id > last_alerted_change_id` 인 변경이 있는 구독마다(계정당 틱 1건 `CveChangeAlertService`, 기기 전용 `CVE_CHANGE`, 스위치 `CVE_CHANGE_ALERT_ENABLED`), 값은 원문 그대로 (설계 `docs/superpowers/specs/2026-12-06-cve-change-subscription-design.md`).
- 관심 사안 후속 알림(`FollowedStoryAlertService`, 알림 틱)은 설정 `FOLLOWED_STORY_ALERT_ENABLED`(기본 꺼짐)와 계정 값이 모두 켜져야 나가요. 사안당 하루(서울) 1번(`last_alerted_at`, 사안 기사가 겹치는 관심은 한 사안), 알림 틱은 서버 1대만 실행(`PushTickLock`), 계정마다 틱 1회에 사안 1개, 푸시 `notificationKind=FOLLOWED_STORY_UPDATE` + 가장 최근 `articleId`, 방해 금지 시간은 보류.
- 운영 설정(`application-prod.yml`)에만 두는 값: `secbrief.auth.kakao.native-app-key`, `secbrief.auth.firebase.service-account-json`(base64), `secbrief.auth.kakao.admin-key`. 없으면 카카오 로그인이 보이지 않고 Firebase 사용자 삭제가 실패 목록에 남아요. 서버는 정상 기동해요.
- 계정 삭제: DB 삭제 커밋 뒤 카카오 계정은 연결 끊기(`KakaoUnlinkClient`, `secbrief.auth.kakao.admin-key`, 이미 끊긴 회원은 성공), 모든 계정은 Firebase 사용자 삭제를 해요(작업마다 3번 시도). 실패는 `provider_cleanup_failure` 에 남고 `/admin/accounts` 에서 다시 시도해요.

### 서비스 계정 키가 새면

1. Google Cloud 콘솔 > 프로젝트 `secbrief-515308` > IAM > 서비스 계정 `secbrief-auth-server` > 키: 새 JSON 키를 만들어요.
2. base64 로 바꿔 운영 설정을 백업한 뒤 `service-account-json` 을 갈아 끼우고, Secret `APPLICATION_PROD_YML` 과 NAS 설정을 함께 갱신해 서버를 다시 배포해요.
3. 카카오 로그인과 계정 삭제가 되는지 확인한 뒤 옛 키를 콘솔에서 삭제해요. 값은 이슈·로그·커밋에 남기지 않아요.

## 설정 저장소 (관리자 화면에서 바꾸는 값)

`ConfigKey`(SB-Common `common.config`)가 단일 원본이다. 읽는 순서는 **설정 저장소(`system_config`) > 운영 설정(`application*.yml`) > `ConfigKey` 기본값**이고, 바꾼 값은 30초 안에 반영된다.

| ConfigKey | 같은 값의 운영 설정 키 (`secbrief.`) | 기본값 |
|---|---|---|
| `AI_PROVIDER_PRIORITY` | `ai.provider` | `anthropic` |
| `ANTHROPIC_API_KEYS` (비밀, AI 키 화면 전용) | 없음 (`ai.anthropic-api-key` 는 켜진 키가 없을 때의 fallback) | 없음 |
| `OPENAI_API_KEYS`, `GOOGLE_API_KEYS` (비밀, AI 키 화면 전용) | 없음 (운영 설정 fallback 없음) | 없음 |
| `OPENAI_MODEL`, `GOOGLE_MODEL` | 없음 (Anthropic 모델은 `ai.model` 로 고정이라 설정 저장소에 없음) | `gpt-6-luna`, `gemini-3.5-flash-lite` |
| `OPENAI_REASONING_EFFORT` (`none`·`minimal`·`low`·`medium`·`high`), `GOOGLE_THINKING_LEVEL` (`minimal`·`low`·`medium`·`high`) | 없음 | `none`, `minimal` (모델마다 받는 값이 다름: 모델을 바꾼 뒤 400 이면 `low`) |
| `AI_TITLE_BATCH_SIZE`, `AI_REQUEST_BATCH_SIZE` | `ai.batch-size`, `ai.request-batch-size` | 20, 10 |
| `SUMMARY_BATCH_SIZE`, `SUMMARY_DAILY_LIMIT` | `summary.batch-size`, `summary.daily-limit` | 10, 1000 |
| `SUMMARY_HIGH_PRIORITY_RESERVE_PERCENT` | 없음 | 20 (하루 상한 중 긴급·KEV·CVSS 9.0 이상·HEADLINE 몫, #252) |
| `AI_DAILY_BUDGET_USD` | 없음 | -1 (예산 확인 끔) |
| `AI_MONTHLY_BUDGET_USD` | 없음 | 50 (이번 달 AI 호출 전체 추정 비용 상한, 닿으면 다음 달까지 AI 처리 쉼, #252) |
| `PRICE_ANTHROPIC_INPUT_PER_1M`, `PRICE_ANTHROPIC_OUTPUT_PER_1M` | 없음 | 0.10, 0.50 |
| `PRICE_OPENAI_INPUT_PER_1M`, `PRICE_OPENAI_OUTPUT_PER_1M` | 없음 | 0.10, 0.50 (기본 모델 `gpt-6-luna` 요금, 모델을 바꾸면 같이 바꿈) |
| `PRICE_GOOGLE_INPUT_PER_1M`, `PRICE_GOOGLE_OUTPUT_PER_1M` | 없음 | 0.30, 2.50 (기본 모델 `gemini-3.5-flash-lite` 요금, 생각 토큰도 출력 단가) |
| `URGENT_ALERT_ENABLED` | 없음 (`push.enabled=false` 면 이 값과 무관하게 꺼짐) | true |
| `AD_ENABLED` (앱 광고 원격 끄기, #231) | 없음. 앱은 `GET /api/v1/ads/config` → `{isAdEnabled}` 로 실행마다 읽음 | false (꺼져 있으면 앱이 동의 창·광고 요청을 하지 않음) |

- 비밀 종류는 AES-256-GCM 으로 암호화해 저장한다 (`enc:v1:` + Base64(nonce ‖ 암호문 ‖ tag), AAD = 설정 키 이름). 값은 화면·이력·감사 기록·로그에 남기지 않는다.
- 키는 제공자(Anthropic·OpenAI·Google)별 목록의 우선순위대로 쓰고 401·402·403·429·529·5xx·연결 실패·크레딧 부족이면 다음 키로 넘어간다 (실패한 키는 5분 뒤로 미룸). 호출마다 `ai_call_log` 에 제공자·모델·키 별명과 함께 1행이 남는다. 이 순회·기록은 `AiApiKeyCallRunner` 한 곳이 맡는다.
- 관리자 화면 주소는 제공자 코드를 담는다 (`/admin/ai-keys/{providerCode}/...`). OpenAI 는 Responses API(`/v1/responses`), Google 은 Interactions API(`/v1beta/interactions`)를 부르고, 출력 스키마는 제공자별 변환기(`advisory.ai.schema`)가 각 제공자가 받는 부분집합으로 바꾼다.

새 제공자를 붙일 때: AI 는 `StructuredCompletionClient` 구현 1개 (제목 분석·기사 요약이 같이 씀, 키 목록으로 부르는 제공자는 `KeyedAiProvider` 값 1개 + `AiApiKeyCallRunner` 사용), 푸시는 `PushSender` 구현 1개, 수집 방식은 `ArticleCollector` 구현 1개 + `FeedFormat` 값, 이미지 저장소는 `ArticleImageStorage` 구현 1개 (기사·공지 이미지 공용: 저장·읽기·지우기), 임베딩은 `TextEmbeddingProvider` 구현 1개.

## 검증

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./gradlew compileJava                 # 컴파일 확인
./gradlew test --tests '*Xxx*'        # 바꾼 코드를 겨누는 테스트만
```

서버 기동에는 PostgreSQL 이 필요하다 (`DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`).

## 배포 (Synology)

| 항목 | 값 |
|---|---|
| 워크플로 | `.github/workflows/PROJECT-SPRING-SYNOLOGY-SECBRIEF-CICD.yaml` (`deploy` 푸시, `server/**` 변경 시) |
| 이미지 | Docker Hub `{DOCKERHUB_USERNAME}/secbrief-back` (태그: 브랜치, 버전, `sha-짧은해시`) |
| 컨테이너 | `secbrief-back-blue` / `secbrief-back-green` (Traefik Blue-Green, 헬스 `/actuator/health`) |
| 도메인 | `api.secbrief.suhsaechan.kr` > DSM 리버스 프록시 > Traefik 8079 |
| 운영 설정 | Secret `APPLICATION_PROD_YML` > NAS `/volume1/projects/secbrief/backend/config/application-prod.yml` > `/app/config` |
| DB | NAS 공용 PostgreSQL, DB `secbrief` + NAS 공용 계정 (프로젝트별 계정 없음, 접속 정보는 운영 설정에만) |
| 롤백 | 워크플로 수동 실행 `rollback_image_tag` 에 이전 태그 입력 |

## 출처 수집 이상 감지 · 운영자 알림 (#167)

설계: [docs/superpowers/specs/2026-11-29-source-health-monitoring-design.md](../docs/superpowers/specs/2026-11-29-source-health-monitoring-design.md)

- 감시 항목은 `HealthMonitor` 빈 하나로 더한다 (code·이름·기준값 설정 키·판정). 감지 기록·쿨다운·회복·알림은 공통 틀(`HealthCheckRunner` > `HealthIncidentLifecycle` > `OperatorAlertNotifier`), 운영자 처리는 공통 검토 큐가 맡는다. 판정 1회 안에서 같은 재료는 `HealthCheckTickCache` 로 한 번만 읽는다.
- 출처 감시 5종(`SOURCE_STALLED`, `SOURCE_COLLECT_FAILING`, `SOURCE_FORMAT_CHANGED`, `SOURCE_SURGE`, `SOURCE_NOT_RUNNING`)은 기사 게시 시각 최근 8주 기준선(요일 평균 + 시간대 비중)과 `collect_run` 항목 수·응답 코드(V0.18.3, 이전 기록은 null 이라 판정에서 뺌)로 판정한다. `SOURCE_NOT_RUNNING`(#443)은 켜졌는데 수집 기록이 없거나 오래 끊긴 출처를 알린다(키가 없어 건너뛰는 출처 포함).
- 감지 기록(`health_incident`, 이상 1번 = 1행)은 감지 원천 데이터다 (처음·마지막 감지, 회복, 알림 시각). 운영자 처리는 공통 검토 큐 종류 `OPERATION_HEALTH`(V0.18.3 review_kind 행, `HealthReviewKindHandler`: 확인·무시 1일)이고, 감지 기록 1건이 검토 대상 1개다. 정상이 20분 이어지면 회복이고, 대기로 남은 대상은 시스템이 `recover` 로 처리한다.
- 운영자 알림은 관리자 웹 알림(Web Push)이다. 서버 키(VAPID)는 설정 저장소 비밀값(`OPERATOR_ALERT_VAPID_KEY_PAIR`, 마스터 키로 암호화)에 처음 등록 때 만들어 둔다. 새 외부 비밀값은 없다. 구독 주소는 허용한 푸시 서비스 호스트만 받는다.
- 알림 시점(`OperatorAlertSchedule`): 처음 감지(주의 > 심각 포함, 재알림 간격 안 재상승 제외)는 09~22시에 바로, 밤에는 `isNightAlertTarget` 감시(5xx·ERROR 급증, 수집 전체 실패, 상태 확인 503)만 바로. DB 연결은 `DatabaseConnectionWatch` 가 따로 바로. 밤에 미룬 것·이어지는 이상·회복은 서울 09시 이후 하루 1통. 키가 없어 안 도는 출처는 화면에 "설정 필요"만 보여요.
- 운영자 알림 채널은 2개예요: 관리자 웹 알림, 관제소 알림 허브(`ControlTowerOperatorAlertChannel` > 관제소가 디스코드로 전달, #267). 토큰은 운영 설정 `secbrief.operator-alert.control-tower.token` 에만 둬요.
- 과다 알림 방지: 한 판정의 항목은 한 통으로 묶고, 같은 항목은 쿨다운(기본 360분)마다 1번, 한 시간 상한(기본 6통)을 넘으면 다음 판정으로 미룬다. 확인·무시한 대상(검토 큐 대기 아님)은 보내지 않는다. NVD 원문 변경 추적 실패(#153)도 감시 항목 `SOURCE_CHANGE_TRACKING_FAILING` 으로 같은 판정을 재사용한다.
- 서버 오류 감시 4종(#267): `SERVER_ERROR_SURGE`(ERROR 로그), `SERVER_HTTP_5XX`, `AI_FAILURE_SURGE`, `COLLECT_ALL_FAILING`. ERROR 로그는 루트 appender(`ServerErrorLogAppender`), 5xx 는 `ServerErrorStatusFilter` 가 세고 `server_error_bucket` 에 10분 구간 건수만 14일 저장해요. 로그 인자 값·예외 문구는 저장하지 않으니 ERROR 로그 메시지 틀에 값을 이어 붙이지 않아요.
- 오류 종류별 알림(#296): `SERVER_ERROR_OCCURRED` 는 ERROR 로그(예외 + 발생 위치)와 5xx(메서드·상태·경로 틀)를 종류마다 1건부터 알려요. 같은 종류가 간격 안에 다시 생기면 바로 알리지 않고 회복 알림은 없어요(`isRecoveryAlertTarget`). `AI_LIMIT_REACHED` 는 서울 날짜마다 1번이에요(`isRenotificationBlocked`).
- 관리자: `/admin/health`(진행 중·최근 회복 기록·알림 기기·시험 알림), 확인·무시는 `/admin/reviews/OPERATION_HEALTH`(대시보드 "검토할 일"에 함께 셈), `/admin/sources/{code}/health`(14일 그래프·요일별 기준선·지금 판정·출처별 기준 조정), 출처 표 배지. 서비스 워커는 `/admin/js/operator-alert-worker.js`(범위 `/admin/`).
