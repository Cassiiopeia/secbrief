# 보안 신규 논문 모음: 초록 AI 요약, 연구 트렌드, 공식 출판처 이동 (#193)

상태: 결정 반영·서버 구현 (2026-11-30), 초록 사용 범위 재결정 반영 (2026-12-01, 8장 1), 4대 학회·KCI 초록 요약 반영 (2026-12-01, #221, 8장 5). 앱은 5장 API 계약으로 만든다

## 목표
- 국내·해외 보안 신규 논문을 모아 **초록만 AI로 한국어 요약**한다.
- 주제별로 묶어 지금 어떤 연구 흐름(트렌드)이 있는지 보여 준다.
- 자세히 보려는 사람은 **공식 출판처**(유료 결제·구독 포함)로 이동한다. 전문(PDF·본문)은 저장하지도 보여 주지도 않는다.

## 서비스 원칙 적용
| 원칙 | 논문 기능에서 |
|---|---|
| 공개 자료만 | 공개 출처만 수집. 초록 요약은 이용 조건이 확인된 출처만(arXiv·ePrint CC0, Crossref 학술지 건별 CC 라이선스, 4대 학회·KCI 는 사용자가 확인, 8장 1·5). Semantic Scholar·DBpia·ScienceON 은 제외 |
| 본문 옮겨 싣지 않기 | 초록 원문을 앱·API에 싣지 않음. AI가 직접 쓴 한국어 요약 + 제목·저자·학회·날짜만 |
| 출처 링크 | 모든 논문에 공식 출판처 링크(arXiv 초록 페이지, ePrint 페이지, DOI) 필수. 링크 없는 항목은 저장 안 함 |
| 원문 값만 | 요약에 수치(성능·정확도·버전)를 넣을 때 초록에 있는 값만. 없으면 쓰지 않음 |
| 실패해도 화면은 열림 | 요약 실패 항목은 제목 + 출판처 링크만으로 목록에 표시 |

## 1. 출처 조사 (2026-11-30, curl 로 직접 요청)

### 1.1 출처별 이용 조건

| 출처 | 접근 (확인 결과) | 키 | 초록 | 이용 조건 근거 | 판정 | 하루 예상 |
|---|---|---|---|---|---|---|
| arXiv cs.CR | RSS `https://rss.arxiv.org/rss/cs.CR` 200 (항목마다 `dc:rights` 라이선스), API `https://export.arxiv.org/api/query` 200 | 없음 | 있음 | [arXiv API Terms of Use](https://info.arxiv.org/help/api/tou.html): 제목·초록·저자·분류 등 descriptive metadata 는 CC0 1.0, "Retrieve, store, transform, and share" 허용. e-print(PDF·소스) 저장·제공 금지, 초록 페이지 링크 권장, 3초에 1회, arXiv 보증처럼 표시 금지 | **허용** | 평일 신규 약 50 + 교차 등재 약 21 (11/30 피드) |
| IACR ePrint | RSS `https://eprint.iacr.org/rss/`, OAI-PMH `https://eprint.iacr.org/oai` 200 | 없음 | 있음 | [Metadata Harvesting](https://eprint.iacr.org/rss/): "Metadata on this site is offered under a Creative Commons CC0 license", PDF 는 논문별 라이선스 | **허용** | 약 20 (11/25~30 OAI 106건) |
| Crossref | `https://api.crossref.org` 200 | 없음 | 출판사가 넣은 건만 (CCS 이름 2025-10 이후 9,873건 중 1,927건, IEEE S&P 0건, NDSS 10.14722 0건) | [REST API](https://www.crossref.org/documentation/retrieve-metadata/rest-api/): 메타데이터는 사실(CC0), "Some abstracts ... may be subject to copyright by publishers or authors". [Retrieve metadata](https://www.crossref.org/documentation/retrieve-metadata/): 초록은 출판 라이선스 유지 | 메타데이터 허용, 초록은 건별 `license` 가 CC0·CC BY·CC BY-SA 일 때만 (NC·ND 제외, #217) | 학술지 몇 건 |
| OpenAlex | `https://api.openalex.org` 200 | 무료 키 권장 (키 없으면 IP 공용 하루 $0.10, 키 있으면 하루 $1) | 역색인만 (`abstract_inverted_index`, 문서: 법적 이유로 평문 미제공) | [Pricing](https://help.openalex.org/hc/en-us/articles/24397762024087-Pricing): "Every record is released under a CC0". [ToS PDF](https://openalex.org/OpenAlex_termsofservice.pdf): 상표 사용 제한. 초록 자체는 출판사 기록에서 옴 | 메타데이터 허용, 초록 요약은 보류 | 보안 개념 필터 한 달 4,120건, 잡음 많음 (법학·수학 섞임) |
| Semantic Scholar | Graph API, 키 없이 429 | 사실상 필요 | 있음 | [API License](https://www.semanticscholar.org/product/api/license): AI2 가 S2 Data 권리 보유, 재배포·재판매·재라이선스 금지, 인용 표시 의무. 상업 앱 표시 허용 문구 확인 못 함 | **확인 못 함, 제외** | - |
| USENIX Security | 회차 technical-sessions 페이지 200 | - | 페이지에 공개 | 페이지 문구 "Paper abstracts are available to everyone", "Copyright to the individual works is retained by the author[s]". 재사용 조건 문서 못 찾음 | **확인 못 함** (제목·링크만 가능) | 연 1회 묶음 |
| NDSS | `ndss2026/accepted-papers/` 200 | - | 논문 페이지에 있음 | 재사용 조건 문서 못 찾음, Crossref 에 초록 없음 | **확인 못 함** (제목·링크만 가능) | 연 1회 묶음 |
| IEEE S&P | `sp2026.ieee-security.org/accepted-papers.html` 200 | Xplore API 키 필요 | Crossref 에 없음 | Xplore API 약관 확인 못 함 | **확인 못 함** (제목·링크만 가능) | 연 1회 묶음 |
| ACM CCS | `dl.acm.org` 403 (자동 요청 차단) | - | Crossref 일부 | Crossref 건별 `license` 따름 | 조건부 (CC0·CC BY·CC BY-SA 건만 요약) | 연 1회 묶음 |
| KCI (한국연구재단) | 공공데이터포털 [KCI 논문정보서비스](https://www.data.go.kr/data/15085348/openapi.do) (`apis.data.go.kr/B552540/KCIOpenApi`) | 필요 (개발계정 하루 5,000건, 무료) | 응답 항목에 초록 | 포털 표기 "이용허락범위 제한 없음". 초록 저작권은 저자·학회에 있어 학회지별 확인 필요 | 메타데이터 허용, 초록 요약은 학회지별 확인 | 정보보호 분야 하루 몇 건 |
| 정보보호학회논문지 (KIISC) | KoreaScience 저널 페이지 200 (ISSN 1598-3986 / 2288-2715), Crossref 0건 | - | KoreaScience·KCI 에 있음 | 학회지 재사용 라이선스 확인 못 함 | **확인 못 함** (KCI 경유 메타데이터·링크만) | 월 1회 발행분 |
| DBpia | Open API `api.dbpia.co.kr` | 필요 | - | 이용약관 확인 못 함 | **확인 못 함, 제외** | - |
| ScienceON (KISTI) | API 게이트웨이, 로그인·키 필요 | 필요 | - | 약관 확인 못 함 | **확인 못 함, 제외** | - |

확인 못 함 = 문서를 찾지 못했거나 상업 앱 표시 허용 여부가 문서에 없음. 추정으로 허용 처리하지 않는다.

1.1 표의 판정은 조사 당시 기록이다. 수집 범위는 8장 결정(1)·(5)를 따른다. 4대 학회 초록 확보 방법은 1.3 에 따로 적는다.

### 1.2 수집하는 출처 (결정 반영)

| source.code | 이름 | feed_format | 주소 (feed_url) | 주기 | 초록 사용 (`paper_abstract_use`) | 초록 보관 |
|---|---|---|---|---|---|---|
| `ARXIV_CS_CR` | arXiv cs.CR | `ARXIV_RSS` | `https://rss.arxiv.org/rss/cs.CR` (new·cross 만, replace 제외, ETag) | 6시간 | `SUMMARIZE` 요약 | 보관 (CC0) |
| `IACR_EPRINT` | IACR ePrint | `IACR_OAI` | `https://eprint.iacr.org/oai` (`ListRecords from=since-1일`, resumptionToken 10쪽) | 하루 | `SUMMARIZE` 요약 | 보관 (CC0) |
| `CROSSREF_SECURITY_JOURNALS` | 보안 학술지 (Crossref) | `CROSSREF_API` | ISSN 4개 (TIFS, TDSC, ACM TOPS, Computers & Security) | 하루 | `CC_LICENSE_ONLY` 건별 CC0·CC BY·CC BY-SA 초록만 (NC·ND 제외) | 요약 뒤 지움 |
| `ACM_CCS` | ACM CCS (Crossref) | `CROSSREF_API` | `query.container-title=ACM SIGSAC ... Communications Security` + 낱말 전부 맞는 학회명만 | 하루 | `SUMMARIZE` 요약 (V0.18.7, #221) | 요약 뒤 지움 |
| `USENIX_SECURITY` | USENIX Security | `USENIX_SESSIONS` | `.../usenixsecurity{yy}/technical-sessions` (올해·내년, 404 연도는 건너뜀) | 하루 | `SUMMARIZE` 요약 (V0.18.7, #221) | 요약 뒤 지움 |
| `IEEE_SP` | IEEE S&P | `IEEE_SP_ACCEPTED` | `https://sp{yyyy}.ieee-security.org/accepted-papers.html` | 하루 | `SUMMARIZE` 요약 (V0.18.7, #221) | 요약 뒤 지움 |
| `NDSS` | NDSS | `NDSS_ACCEPTED` | `.../ndss{yyyy}/accepted-papers/` (제목·링크만이면 논문 페이지를 열지 않음. 요약이면 새 논문 페이지만 한 번에 40건, 1초 간격) | 하루 | `SUMMARIZE` 요약 (V0.18.7, #221) | 요약 뒤 지움 |
| `KCI_PAPERS` | KCI 국내 학술지 | `KCI_API` | 공공데이터포털 `openApiM310List` (학술지 ID별, 마지막 쪽부터 3쪽) | 하루 | `SUMMARIZE` 응답 초록 요약 (V0.18.7, #221, 키 생기면) | 요약 뒤 지움 |

- `CC_LICENSE_ONLY` 건별 라이선스 판정 (#217, 허용 목록 방식, `PaperAbstractUse` 한 곳):

  | 라이선스 | 요약 | 근거 |
  |---|---|---|
  | CC0 (`/publicdomain/zero/`) | 허용 | 권리 포기 |
  | CC BY (`/licenses/by/`) | 허용 | 출처 표시만 조건 (출처 링크를 항상 붙임) |
  | CC BY-SA (`/licenses/by-sa/`) | 허용 | 변경물은 같은 조건 공유. 요약은 앱 안 표시만이고 출처·라이선스 링크를 함께 보임 |
  | CC BY-ND, BY-NC-ND | 제외 | AI 요약은 원문을 바꿔 만든 변경물(Adapted Material)로 볼 수 있어 변경 금지 조건에 걸림 |
  | CC BY-NC, BY-NC-SA, BY-NC-ND | 제외 | 앱은 상업 서비스로 볼 수 있어 비영리 조건에 걸림 |
  | 그 밖의 주소 (출판사 TDM 라이선스, Public Domain Mark 등), 값 없음 | 제외 | 이용 조건 미확인 |

  주소 뒤 버전·국가·`legalcode`(`/by/4.0/`, `/by/3.0/us/`, `/by/4.0/legalcode`)는 그대로 인정한다. 2026-12-01 운영 Crossref 195건 중 by-nc 1건·by-nc-nd 1건이 있었고, 둘 다 초록이 없어 요약된 적은 없다.
- 초록 사용 범위는 출처 행 값(`source.paper_abstract_use`)이 단일 원본이다. 수집 서비스가 저장 전에 범위 밖 초록을 버린다(저장·해시·요약 입력 모두 안 함). 약관을 확인하면 관리자 논문 화면 출처 탭에서 바꾸고 다음 수집부터 적용한다. 값이 없는 논문 출처는 제목·링크만으로 본다.
- 제목·링크만 출처도 AI 제목 분류(한국어 제목·분야)는 한다. 입력은 원문 제목뿐이다.
- ACM DL(403)은 Crossref 로 대신한다. IEEE S&P 는 Crossref 에 없어 accepted-papers 페이지의 제목·저자만 받고, 출판처 링크는 그 페이지다. 두 학회의 초록은 1.3 방법으로 따로 받는다.
- KCI 는 관리자 설정 `KCI_API_KEY`(비밀값, 마스터 키로 암호화)와 `KCI_JOURNAL_IDS`(학술지 ID, 쉼표)가 둘 다 있어야 수집한다. 없으면 수집 기록 없이 건너뛰고 관리자 논문 화면 출처 탭에 "KCI 키가 필요해요"를 보인다. 응답 필드 배치는 공공데이터포털 명세로 만들었고 실제 키로는 확인 전이다.
- 학회 페이지 주소의 `{yyyy}`·`{yy}` 는 수집기가 서울 기준 올해·내년으로 바꾼다 (해마다 마이그레이션 불필요).
- 1년에 한두 번 몰아서 올라오는 출처(ACM_CCS, USENIX_SECURITY, IEEE_SP, NDSS, KCI_PAPERS)는 이상 감지(#167)의 멈춤·폭증을 시드로 끈다 (`health_check_rule`, 출처 상태 화면에서 다시 켬). 수집 실패·형식 변경 감시는 모든 논문 출처에 그대로 걸린다.

### 1.3 4대 학회·KCI 초록 확보 (#221, 2026-12-01 curl·로컬 실측)

| 출처 | 초록을 얻는 곳 | 언제 | 실측 (운영 논문 표본) |
|---|---|---|---|
| USENIX Security | 발표 일정 페이지 한 장의 `.field-name-field-paper-description-long` (발표 페이지 Abstract 와 같은 글) | 매일 수집. 이미 저장한 발표는 같은 출처 다시 수집에서 초록 없음 행만 채움 | 381건 중 380건 |
| NDSS | 논문 페이지(`ndss-paper/...`) `.paper-data` 의 저자 문단 다음 문단 | 새 논문은 수집 때(40건, 1초 간격), 저장된 논문은 초록 다시 받기 | 5건 중 5건 |
| IEEE S&P | arXiv API 제목 구 검색(5건) > 제목 정규화 키(`PaperTitleKey`)가 완전히 같은 논문의 초록만. 비슷한 제목·추측 매칭 없음 | 초록 다시 받기 | 50건 중 14건 (28%), 나머지는 arXiv 검색 결과 0건 |
| ACM CCS | Crossref `works/{doi}` 의 `abstract` > 없으면 IEEE S&P 와 같은 arXiv 제목 완전 일치. `dl.acm.org` 는 403 이라 받지 않음 | 초록 다시 받기 | 2026 회차 Crossref 초록 19건 중 0건, arXiv 일치 20건 중 8건 (40%) |
| KCI | 공공데이터포털 응답의 초록 (한글 > 영문) | 수집 때 | 키 없음, 확인 전 |

- 초록 다시 받기 (`PaperAbstractBackfillService`, 10분 틱): 켜진 출처 중 초록 사용이 `SUMMARIZE` 이고 받기 구현(`PaperAbstractFetcher`: NDSS·IEEE S&P·Crossref)이 있는 출처의 초록 없음 논문만. Crossref 학술지(`CC_LICENSE_ONLY`)는 다시 받지 않는다 (#217 판정 유지).
- 처리량: 한 틱 10건, 하루 300건, 논문 사이 2초, arXiv 는 3.1초 간격 (API 조건 3초에 1회), Crossref 는 수집과 같은 2초 간격을 공유. 요약 대기가 30건 이상이면 쉬고, 틱 중에도 요약 대기가 상한에 닿으면 멈춘다 (보관하지 않는 초록을 요약 전까지 오래 들고 있지 않게). 한 틱 건수·하루 상한·쉬는 요약 대기 건수는 관리자 설정 `PAPER_ABSTRACT_BACKFILL_*` (#225), 오늘 처리 수는 `abstract_fetch_attempted_at` 으로 세어 재시작해도 유지. 요청 간격과 한 틱 시간 상한(5분)은 `secbrief.paper.abstract-backfill-*`. 쉬는 이유는 상태가 바뀔 때만 info 로그(`[paper abstract] state changed`)로 남기고 관리자 논문 화면에 한 줄로 보여 준다.
- 실행기 (#225): 논문 틱 5개는 전용 실행기 `paperTaskScheduler`(스레드 `secbrief.paper.scheduler-pool-size`, 기본 3)에서 돌아 기사 틱(기본 실행기 1 스레드)과 서로 막지 않는다. 모든 틱은 fixedDelay 라 같은 틱은 겹쳐 돌지 않는다.
- 못 찾은 논문은 시도 시각(`paper.abstract_fetch_attempted_at`)을 남기고 30일 뒤에 다시 본다 (arXiv 에 늦게 올라오는 논문). 요청 실패도 시도로 남기고, 연속 3건 실패면 그 틱을 멈춘다.
- 받은 초록은 수집한 초록과 같은 규칙: 80자 미만은 없음으로 보고, 채우면 요약 대기, 요약이 끝나면 지우고 해시만 남긴다 (`is_abstract_retained` false). arXiv 에서 찾은 초록이어도 논문의 출판처 링크·라이선스 값은 학회 것을 그대로 둔다.
- 관리자 다시 요약: 초록이 남아 있지 않아도 다시 받을 수 있는 출처면 그 자리에서 다시 받아 요약 대기에 넣는다 (못 찾으면 `PAPER_ABSTRACT_NOT_AVAILABLE`).

## 2. 데이터 모델 (V0.18.5)

### 2.1 출처는 source 재사용, 논문은 전용 표 (B안 확정)
- `source.kind = PAPER` (`ArticleKind.PAPER`, 출처 전용: 논문은 article 에 저장하지 않음). 기사 수집(`ArticleCollectService`)·공개 출처 목록(`/api/v1/sources`)·브리핑 집계는 PAPER 출처를 뺀다.
- 수집 기록은 기사와 같은 `collect_run`·`CollectRunRecorder` 를 쓴다. 이상 감지(#167)의 기사 기준선·제목 중복 조회는 `article ∪ paper` 를 본다.

### 2.2 표

| 표 | 1행 | 핵심 열 |
|---|---|---|
| `paper_topic` | 연구 분야 1개 (시드 11개, 관리자 편집) | `code`(영어 대문자, API 값), `name`, `ai_description`, `is_visible`, `display_order`. `OTHER` 는 숨길 수 없음 |
| `paper` | 논문 1건 | `source_id`, `external_id`(출처 안 식별자, `(source_id, external_id)` 유일), `doi`, `title_key`(정규화 제목 SHA-256: 출처를 넘는 같은 논문), `title`, `translated_title`, `author_names`(앞 3명 + "외 N명"), `author_count`, `venue_name`, `published_at`, `is_published_at_estimated`, `collected_at`, `landing_url`(필수), `content_license_url`, `published_version_url`·`published_version_venue_name`(프리프린트의 출판본), `abstract_text`, `is_abstract_retained`, `abstract_hash`, `summary_status`, `summary_attempt_count`, `summary_failure_reason`, `summary_json`, `summarized_at`, `title_classified_at`, `topic_code`, `is_topic_set_by_admin`, `hidden_at` |
| `paper_source_item` | 출처 항목 1건 > 논문 연결 | 다른 출처의 같은 논문에 합친 항목도 남겨 다음 수집에서 중복으로 봄 |
| `paper_trend_week` | 주(서울 월요일) x 분야 | `paper_count`, `previous_week_count`, `trend_summary`, `representative_paper_ids`(최대 3), `status`(DRAFT·PUBLISHED·HIDDEN), `edited_by` |
| `push_device` 열 4개 | 논문 묶음 설정 | `paper_digest_cadence`(OFF 기본·WEEKLY), `paper_digest_day_of_week`(ISO 1~7), `paper_digest_time`(기본 09:00), `last_paper_digest_week_start` |
| `push_device_paper_topic` | 기기 x 구독 분야 | 비어 있으면 모든 분야 |
| `notification_paper` | 논문 묶음 기록 x 논문 | `notification.kind = PAPER_DIGEST` (기기 전용, 30일 보관) |
| `review_kind` 행 `PAPER_SUMMARY` | 공통 검토 큐 종류 (#168) | 요약 3회 실패 · 초록에 없는 수치 |

- `summary_status`: `PENDING` 대기, `DONE` 완료, `FAILED` 3회 실패(제목·링크만 공개 + 검토 큐), `NO_ABSTRACT` 초록 없음(제목·링크만, 제목 분류로 한국어 제목·분야만 채움).
- `abstract_fetch_attempted_at` (V0.18.7, #221): 초록 다시 받기 마지막 시도 시각. 못 찾은 논문은 30일 뒤에 다시 본다.
- 초록 보관 (8장 4): `is_abstract_retained` 가 true 인 출처(arXiv·ePrint, 메타데이터 CC0)만 요약 뒤에도 보관한다. 그 밖은 요약 대기 동안만 요약 입력으로 들고 있다가 요약이 끝나거나 검토에서 "제목·링크만"·"숨기기"로 닫으면 지우고 `abstract_hash` 만 남긴다 (기사 `source_text` 와 같은 방식). 초록은 어느 API 응답에도, 관리자 화면에도 싣지 않는다.

## 3. 처리 흐름

```
수집(출처별 주기, 10분 틱) > 정규화(필수: 식별자·제목·http(s) 출판처 링크) > 저장·병합
   (같은 출처 항목 = 중복, 다른 출처의 같은 논문 = DOI > 제목 키로 합침: 초록 채우기·출판본 링크)
 > 요약 틱(5분): 초록 있는 대기 논문 > AI 요약(작성 > 검증 > 고쳐 쓰기 1회) > DONE / 실패 3회면 FAILED + 검토 큐
             > 남은 호출로 초록 없는 논문 제목 분류 1묶음(20편, 한국어 제목·분야)
 > 트렌드 틱(1시간): 지난주 분야별 건수·지난주 건수·대표 3편을 매번 다시 계산 + 단락 없는 분야만 AI 단락 초안 > 관리자 게시 (#209)
 > 묶음 알림 틱(15분): 받을 요일·시각이 된 기기 > 지난 7일 수집 + 구독 분야 최대 10편 > PAPER_DIGEST 1통
```

- AI 는 기존 `SelectedStructuredCompletionClient`(제공자 우선순위·키 순회·`ai_call_log`)와 하루 예산(`AiDailyBudgetGuard`)을 그대로 쓴다. 호출 용도는 `PAPER_SUMMARY`, `PAPER_SUMMARY_REPAIR`, `PAPER_TITLE_CLASSIFICATION`, `PAPER_TREND`.
- 요약 출력: `{translatedTitle, oneLine, problem, approach, result, topicCode(분야 enum), keywords[]}`. 검증(`PaperSummaryPolicy`, AI 없음): 빈 값, 길이(한 줄 90자, 핵심 160자, 키워드 5개), **요약 속 수치가 초록·제목에 있는지**(값 비교, 45 = 45.0, 단위 없는 한 자리 개수 표현은 제외), 원문에 없는 한자, 모르는 분야.
- 트렌드 단락 입력은 그 주 분야 논문의 **요약**(한국어 제목·한 줄·결과)이고 초록이 아니다. 수치는 입력에 있는 값만, 400자 이내. 관리자가 고치거나 게시한 단락은 다시 만들어도 덮지 않는다.
- 처리량은 관리자 설정 `PAPER_SUMMARY_BATCH_SIZE`(10), `PAPER_SUMMARY_DAILY_LIMIT`(하루 200 호출)이다. 틱 주기는 `secbrief.paper.*`(application.yml), 끄기는 `secbrief.paper.enabled=false`.

## 4. 관리자 화면 (`/admin/papers`, 사이드바 "수집" 묶음에 1줄)
1. **논문·요약 검토**: 상태·출처·분야·숨김 조건 목록, 다시 요약(초록이 남아 있거나 출처에서 다시 받을 수 있을 때, #221), 숨기기·다시 보이기, 분야 바꾸기, 공식 출판처 링크. 요약 실패는 공통 검토 큐 `/admin/reviews/PAPER_SUMMARY`(다시 요약 · 제목·링크만 공개 · 숨기기)
2. **주간 트렌드**: 주 고르기, 분야별 건수·증감·대표 논문, 단락 고치기·게시·숨기기, 주 다시 만들기
3. **연구 분야**: 추가·이름·AI 설명·순서·숨김 (`OTHER` 는 숨김 불가)
4. **출처**: 논문 출처 8곳의 켜짐·주기·마지막 수집·논문 수·"키 필요" 배지·초록 사용 범위(바꾸기, 감사 기록 `PAPER_SOURCE_ABSTRACT_USE_CHANGE`). 켜기·주기는 기존 출처 화면 `/admin/sources?kind=PAPER`, KCI 키·학술지 ID·처리량은 `/admin/settings`

## 5. 앱 API 계약 (앱 에이전트용, 모두 인증 없음, 성공은 `{"data": ...}`, 실패는 `{"errorCode", "message"}`)

### 5.1 엔드포인트

| 메서드 · 경로 | 요청 | 응답 `data` | 오류 |
|---|---|---|---|
| `GET /api/v1/papers/topics` | - | `{topics: [PaperTopic]}` 보이는 분야, 순서대로 | - |
| `GET /api/v1/papers?topicCode=&sourceCode=&cursor=&size=` | 모두 선택. `size` 기본 20 · 최대 50 (범위 밖은 맞춤) | `{items: [PaperCard], nextCursor}` 최신 게시순, 마지막 쪽이면 `nextCursor` null | 깨진 커서 `INVALID_CURSOR`(400) |
| `GET /api/v1/papers/{paperId}` | - | `PaperDetail` | 없거나 숨김 `RESOURCE_NOT_FOUND`(404) |
| `GET /api/v1/papers/trends?weekStartDate=YYYY-MM-DD` | 선택 (없으면 트렌드가 있는 가장 최근 주) | `PaperTrend` | 그 주가 없으면 `PAPER_TREND_NOT_FOUND`(404) |
| `PUT /api/v1/push-devices/paper-digest` | `PaperDigestSettingsRequest` | `PaperDigestSettings` | 토큰·플랫폼·주기 누락·형식 `VALIDATION_ERROR`(400), 모르는 주기·요일 값 `MESSAGE_NOT_READABLE`(400), 모르는 시간대 `INVALID_TIME_ZONE`(400) |
| `GET /api/v1/notifications/{id}` (`kind = PAPER_DIGEST`) | - | 기존 상세 + `paperDigest: {paperCount, papers: [PaperCard]}` (다른 종류는 null) | - |

### 5.2 응답 모양

| 모양 | 필드 |
|---|---|
| `PaperTopic` | `code` (예: `AI_SECURITY`), `name` (예: `AI·LLM 보안`), `displayOrder` |
| `PaperCard` | `id`, `title`(원문 제목), `translatedTitle`(없으면 null), `oneLine`(없으면 null), `authorNames`(앞 3명 + "외 N명", 빈 문자열 가능), `venueName`, `sourceCode`, `sourceName`, `publishedAt`(ISO), `isPublishedAtEstimated`, `topicCode`(null 가능), `landingUrl`(공식 출판처, 항상 있음), `isSummaryPending` |
| `PaperDetail` | `PaperCard` 의 값 + `keyPoints: {problem, approach, result}`(없으면 null), `keywords[]`, `authorCount`, `doi`(null 가능), `publishedVersion: {url, venueName}`(null 가능), `contentLicenseUrl`, `summaryStatus`(`PENDING`·`DONE`·`FAILED`·`NO_ABSTRACT`), `summarizedAt` |
| `PaperTrend` | `weekStartDate`, `weekEndDate`(일요일), `totalPaperCount`, `previousWeekTotalCount`, `topics: [{topicCode, topicName, paperCount, previousWeekCount, changeCount, trendSummary(게시 전 null), representativePapers: [PaperCard] (최대 3)}]` 논문 많은 순, `availableWeekStartDates[]` 최신순. 트렌드가 하나도 없으면 날짜 null·빈 목록 |
| `PaperDigestSettingsRequest` | `pushToken`(Expo 토큰, 필수), `platform`(`IOS`·`ANDROID`, 필수), `cadence`(`OFF`·`WEEKLY`, 필수), `topicCodes[]`(선택, 비우면 모든 분야, 모르는·숨긴 code 는 빠짐), `dayOfWeek`(`MONDAY`~`SUNDAY`, 없으면 월요일), `deliveryTime`(`HH:mm`, 없으면 09:00), `timeZone`(IANA, 선택: 없으면 저장된 방해 금지 시간대) |
| `PaperDigestSettings` | `cadence`, `topicCodes[]`(글자순), `dayOfWeek`, `deliveryTime`, `timeZone`, `isDeviceRegistered`(끄면서 받을 알림이 하나도 없어 기기 행을 지웠으면 false) |

### 5.3 앱 화면 규칙
- 위치: **별도 하단 탭** "논문" (8장 2). 목록 `/papers`(분야 칩 = `topics`, 최신순 카드), 상세 `/papers/[paperId]`, 트렌드 `/papers/trends`.
- 카드 제목은 `translatedTitle ?? title`, 한 줄은 `oneLine` 이 null 이면 싣지 않는다. `isSummaryPending` 이면 "요약을 준비하고 있어요".
- 상세 주 버튼 "공식 출판처에서 보기"는 `landingUrl` 을 외부 브라우저로 연다. `publishedVersion` 이 있으면 보조 버튼 "출판본 보기". 안내 문구 "AI가 초록을 요약했어요. 정확한 내용은 원문에서 확인해요". 초록·PDF 보기는 없다.
- `summaryStatus` 가 `FAILED`·`NO_ABSTRACT` 면 요약 칸 대신 원문 제목 + 출판처 링크만 (서비스 원칙 5).
- 알림 설정 화면에 "새 논문 묶음 받기" (기본 꺼짐) + 분야 고르기 + 요일·시각. 저장은 `PUT /api/v1/push-devices/paper-digest`, 기존 `PUT /api/v1/push-devices` 는 논문 설정을 건드리지 않는다 (논문 묶음을 켠 기기는 다른 알림을 모두 꺼도 지우지 않음).
- 푸시 data: `notificationKind = PAPER_DIGEST`, `notificationId`, `targetTab = papers`. 누르면 `GET /api/v1/notifications/{id}` 의 `paperDigest` 로 묶음 화면을 연다 (알림함 목록에는 보이지 않음). 피드백은 기존 `POST /api/v1/notifications/{id}/feedback` 그대로.

## 6. 비용 추정
- 건수: arXiv 약 70 + ePrint 약 20 + 학술지·KCI 몇 건 = 하루 약 100건. 학회 회차가 열리는 날은 수백 건이 한꺼번에 들어오고, 하루 상한(200 호출)에 걸리면 다음 날로 넘어간다.
- #221 전환 때 밀린 학회 논문: USENIX 약 380 + NDSS 약 265 + IEEE S&P 약 70 (28%) + ACM CCS 약 180 (40%) = 약 900건이 초록을 얻어 요약 대기로 들어온다. 하루 상한 200 호출 중 일상 수집분을 뺀 몫으로 처리하므로 며칠에 걸쳐 끝난다.
- 토큰: 요약 1건 입력 약 900, 출력 약 350 > 하루 입력 약 9만, 출력 약 3.5만. 제목 분류는 20편에 1호출. 트렌드는 주 1회 분야 11개 x 입력 약 3,000.
- 금액은 그때 관리자 AI 설정의 모델 단가로 계산하고 이 문서에서 추정하지 않는다. 외부 API(arXiv·ePrint·Crossref·KCI)는 무료.

## 7. 하지 않는 것
- 논문 전문(PDF·본문) 저장·표시·앱 안 열람
- 초록 원문을 화면·API 에 싣기 (관리자 화면 포함)
- Semantic Scholar, DBpia, ScienceON, OpenAlex 수집
- 비공식 사본·우회 다운로드 링크
- 초록에 없는 수치·버전을 만들어 싣기

## 8. 결정 (2026-11-30, 사용자)
1. **출처 범위**: 전부 넣는다 (arXiv cs.CR, IACR ePrint, KCI, Crossref, 4대 학회 USENIX Security·IEEE S&P·ACM CCS·NDSS). **초록 요약 범위 (2026-12-01 재결정)**: arXiv·ePrint 는 초록 요약, Crossref 는 링크 보강 + 건별 CC0·CC BY·CC BY-SA 초록만, KCI 는 메타데이터만, 4대 학회는 약관 확인 전까지 제목·링크만 (1.2 표 `paper_abstract_use`). 원문 초록·PDF 재게시 금지, 공식 출판처 링크 필수. Semantic Scholar·DBpia·ScienceON 은 키·약관 문제로 제외. KCI 키는 관리자 설정(비밀값 암호화 저장), 없으면 건너뛰고 관리자 화면에 "키 필요". 학회는 공개 accepted-papers 페이지나 Crossref, ACM DL(403)은 Crossref 로.
2. **앱 위치**: 별도 하단 탭. 앱 구현은 다음 단계(다른 작업), 이번에는 5장 API 계약을 확정한다.
3. **알림**: 원하는 사용자에게만 묶음으로. 기존 알림 기기·방해 금지 시간·알림함·피드백 구조를 재사용해 논문 분야 구독 + 주기(주간 묶음). 기본 꺼짐. 주기는 `PaperDigestCadence` 값 1개를 더해 늘린다.
4. **초록 보관**: CC0 출처(arXiv·ePrint)만 서버 내부에 재요약용으로 보관하고 API 로는 절대 내보내지 않는다. 나머지는 중복 확인용 해시만 남긴다 (요약 대기 동안만 요약 입력으로 들고 있음). 다시 요약이 필요하면 출처에서 다시 받는다 (#221).
5. **4대 학회·KCI 초록 요약 (2026-12-01, #221)**: USENIX Security·IEEE S&P·ACM CCS·NDSS·KCI 도 초록을 AI 로 요약한다. 사용자가 저작권을 직접 확인했다. 1장 1.1 의 "확인 못 함" 판정과 8장 1 의 "제목·링크만" 을 이 결정이 대신한다. 초록은 요약 입력으로만 쓰고 요약 뒤 지우며 앱·API 에는 싣지 않는다. Crossref 학술지의 건별 CC 라이선스 판정(#217)은 그대로 둔다. 확보 방법은 1.3.
