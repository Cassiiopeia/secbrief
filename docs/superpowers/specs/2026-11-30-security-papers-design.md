# 보안 신규 논문 모음: 초록 AI 요약, 연구 트렌드, 공식 출판처 이동 (#193)

상태: 설계 초안 (구현 전, 미결정 항목은 맨 아래)

## 목표
- 국내·해외 보안 신규 논문을 모아 **초록만 AI로 한국어 요약**한다.
- 주제별로 묶어 지금 어떤 연구 흐름(트렌드)이 있는지 보여 준다.
- 자세히 보려는 사람은 **공식 출판처**(유료 결제·구독 포함)로 이동한다. 전문(PDF·본문)은 저장하지도 보여 주지도 않는다.

## 서비스 원칙 적용
| 원칙 | 논문 기능에서 |
|---|---|
| 공개 자료만 | 이용 조건을 문서로 확인한 공개 출처만 수집. 확인 못 한 출처는 제외하거나 제목·링크만 |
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
| Crossref | `https://api.crossref.org` 200 | 없음 | 출판사가 넣은 건만 (CCS 이름 2025-10 이후 9,873건 중 1,927건, IEEE S&P 0건, NDSS 10.14722 0건) | [REST API](https://www.crossref.org/documentation/retrieve-metadata/rest-api/): 메타데이터는 사실(CC0), "Some abstracts ... may be subject to copyright by publishers or authors". [Retrieve metadata](https://www.crossref.org/documentation/retrieve-metadata/): 초록은 출판 라이선스 유지 | 메타데이터 허용, 초록은 건별 `license` 가 CC BY 계열일 때만 | 학술지 몇 건 |
| OpenAlex | `https://api.openalex.org` 200 | 무료 키 권장 (키 없으면 IP 공용 하루 $0.10, 키 있으면 하루 $1) | 역색인만 (`abstract_inverted_index`, 문서: 법적 이유로 평문 미제공) | [Pricing](https://help.openalex.org/hc/en-us/articles/24397762024087-Pricing): "Every record is released under a CC0". [ToS PDF](https://openalex.org/OpenAlex_termsofservice.pdf): 상표 사용 제한. 초록 자체는 출판사 기록에서 옴 | 메타데이터 허용, 초록 요약은 보류 | 보안 개념 필터 한 달 4,120건, 잡음 많음 (법학·수학 섞임) |
| Semantic Scholar | Graph API, 키 없이 429 | 사실상 필요 | 있음 | [API License](https://www.semanticscholar.org/product/api/license): AI2 가 S2 Data 권리 보유, 재배포·재판매·재라이선스 금지, 인용 표시 의무. 상업 앱 표시 허용 문구 확인 못 함 | **확인 못 함, 제외** | - |
| USENIX Security | 회차 technical-sessions 페이지 200 | - | 페이지에 공개 | 페이지 문구 "Paper abstracts are available to everyone", "Copyright to the individual works is retained by the author[s]". 재사용 조건 문서 못 찾음 | **확인 못 함** (제목·링크만 가능) | 연 1회 묶음 |
| NDSS | `ndss2026/accepted-papers/` 200 | - | 논문 페이지에 있음 | 재사용 조건 문서 못 찾음, Crossref 에 초록 없음 | **확인 못 함** (제목·링크만 가능) | 연 1회 묶음 |
| IEEE S&P | `sp2026.ieee-security.org/accepted-papers.html` 200 | Xplore API 키 필요 | Crossref 에 없음 | Xplore API 약관 확인 못 함 | **확인 못 함** (제목·링크만 가능) | 연 1회 묶음 |
| ACM CCS | `dl.acm.org` 403 (자동 요청 차단) | - | Crossref 일부 | Crossref 건별 `license` 따름 | 조건부 (CC BY 건만 요약) | 연 1회 묶음 |
| KCI (한국연구재단) | 공공데이터포털 [KCI 논문정보서비스](https://www.data.go.kr/data/15085348/openapi.do) (`apis.data.go.kr/B552540/KCIOpenApi`) | 필요 (개발계정 하루 5,000건, 무료) | 응답 항목에 초록 | 포털 표기 "이용허락범위 제한 없음". 초록 저작권은 저자·학회에 있어 학회지별 확인 필요 | 메타데이터 허용, 초록 요약은 학회지별 확인 | 정보보호 분야 하루 몇 건 |
| 정보보호학회논문지 (KIISC) | KoreaScience 저널 페이지 200 (ISSN 1598-3986 / 2288-2715), Crossref 0건 | - | KoreaScience·KCI 에 있음 | 학회지 재사용 라이선스 확인 못 함 | **확인 못 함** (KCI 경유 메타데이터·링크만) | 월 1회 발행분 |
| DBpia | Open API `api.dbpia.co.kr` | 필요 | - | 이용약관 확인 못 함 | **확인 못 함, 제외** | - |
| ScienceON (KISTI) | API 게이트웨이, 로그인·키 필요 | 필요 | - | 약관 확인 못 함 | **확인 못 함, 제외** | - |

확인 못 함 = 문서를 찾지 못했거나 상업 앱 표시 허용 여부가 문서에 없음. 추정으로 허용 처리하지 않는다.

### 1.2 추천 출처 순서
1. **arXiv cs.CR**: 메타데이터 CC0 명시, 키 없음, 보안 신규 연구 양이 가장 많음
2. **IACR ePrint**: 메타데이터 CC0 명시, 암호 분야 1차 공개처
3. **KCI (2차)**: 국내 유일하게 이용허락 표기가 있는 공식 API. 처음엔 제목·학회지·링크, 초록 요약은 학회 허락 뒤
4. **Crossref (2차)**: 학회·학술지 DOI·출판처 링크 보강, CC BY 초록만 요약
5. **4대 학회**: 이용 조건 확인 전까지 제목·공식 페이지 링크만 (또는 제외)

arXiv 에 4대 학회 논문 상당수가 먼저 올라오므로, 1차 두 곳만으로도 주요 연구 흐름 대부분을 덮는다.

## 2. 데이터 모델

### 2.1 source·article 재사용 비교

| 안 | 장점 | 단점 |
|---|---|---|
| A. `article` 에 kind PAPER 추가 | 목록·검색·관리자 화면 일부 재사용 | `article` 은 CVE·CVSS·KEV·긴급·알림·이미지·스토리·EPSS 열과 상태가 많음. 논문은 대부분 null, 알림·긴급·스토리 판정에서 매번 제외 조건 필요. 요약 형식(영향 버전·조치)도 다름 |
| **B. 출처는 재사용, 논문은 전용 표 (추천)** | 수집 주기·켜기·끄기·`collect_run`·출처 건강 점검(#167)·관리자 출처 화면을 그대로 씀. 논문 규칙(초록 미노출, 라이선스)을 표 단위로 강제 | 목록·상세 API 와 앱 화면을 새로 만듦 |

추천: **B**. `source` 행에 논문 출처를 시드로 추가(`kind` 는 새 값 `PAPER`, `feed_format` 에 `ARXIV_RSS`, `IACR_OAI`, 2차 `KCI_API`·`CROSSREF_API`). 기사 수집기 선택은 `FeedFormat` 기준이라 기사 경로에 섞이지 않는다. `ArticleKind.PAPER` 를 추가할지, 출처 전용 종류 enum 을 따로 둘지는 구현 때 기사 조회 쿼리 영향을 보고 정한다.

### 2.2 새 표 (Flyway, 버전은 구현 시점 develop 다음 빈 번호)

`paper` (논문 1건, 초록 원문은 API 로 내보내지 않음)
| 열 | 뜻 |
|---|---|
| id, source_id | 출처 (source 참조) |
| external_id | 출처 식별자 (arXiv `2611.35031`, ePrint `2026/3090`, DOI). (source_id, external_id) 유일 |
| doi | 있으면 DOI (학회 출판본과 같은 논문 묶기) |
| title | 원문 제목 (메타데이터, 표시 허용) |
| translated_title | AI 한국어 제목 |
| author_names | 저자 표시 문자열 (앞 3명 + "외 N명") |
| venue_name | 학회·학술지 이름 (arXiv 면 "arXiv 프리프린트") |
| published_at, collected_at | 게시일, 수집 시각 |
| landing_url | 공식 출판처 링크 (arXiv 초록 페이지, ePrint 페이지, `https://doi.org/...`). 필수 |
| content_license_url | 원문 라이선스 (arXiv `dc:rights`, Crossref `license`) |
| abstract_text | 초록 원문 (미결정 4: CC0 출처만 재요약용 보관, 앱 API 응답에 절대 포함 안 함) |
| abstract_hash | 초록 해시 (원문 바뀜 감지, 재요약 판단) |
| summary_status, summary_attempt_count | 요약 대기·완료·실패 |
| summary_json | 한 줄 요약, 핵심 3개(무엇을·어떻게·결과), 연구 분야 코드, 키워드 |
| topic_code | 연구 분야 (paper_topic 참조) |
| is_hidden | 관리자 숨김 |

`paper_topic` (연구 분야 목록: 서버 데이터, 관리자 편집. 예: AI·LLM 보안, 암호, 소프트웨어 취약점, 네트워크, 프라이버시, 하드웨어·부채널, 웹, 모바일, 클라우드, 악성코드)

`paper_trend_week` (주간 트렌드 1행 = 주 x 분야)
| 열 | 뜻 |
|---|---|
| week_start_date, topic_code | 주(월요일, 서울 기준), 분야 |
| paper_count, previous_week_count | 이번 주·지난주 논문 수 |
| trend_summary | AI 한 단락 (입력: 그 주 해당 분야 **요약**들, 초록 아님) |
| representative_paper_ids | 대표 논문 3개 |
| status | 초안·게시·숨김 (관리자 검토 후 게시) |

## 3. 처리 흐름

```
수집(출처별 주기) > 정규화·중복 병합(DOI, arXiv 교차 등재) > 초록 요약 대기
  > AI 요약(한국어 제목, 한 줄, 핵심 3개, 분야) > 검증(원문 링크 있음, 수치는 초록에 있는 값만)
  > 목록 공개 > 주 1회 분야별 집계 + 트렌드 단락 초안 > 관리자 게시
```

- 수집 주기
  - arXiv RSS: 6시간(피드는 평일 하루 1회 갱신, ETag·Last-Modified 로 변경 없으면 304). `replace`·`replace-cross` 항목은 새 글로 보지 않음
  - ePrint OAI-PMH: 하루 1회 `ListRecords from=마지막 수집-1일`
  - KCI·Crossref(2차): 하루 1회
  - 4대 학회: 회차 공개 시 관리자 수동 1회 (제목·링크만)
- 요약: 기존 구조화 출력 클라이언트(`SelectedStructuredCompletionClient`, 제공자 우선순위·키 관리·호출 기록)를 재사용. 입력은 제목 + 초록, 출력 JSON 스키마 고정. 초록 문장을 그대로 옮기지 말라는 규칙과 수치 검증(요약 속 숫자가 초록에 있는지)을 둔다
- 중복: 같은 DOI 나 같은 arXiv id 면 1건으로 병합, 출판본이 생기면 `landing_url` 에 DOI 를 추가 링크로
- 실패: 요약 3회 실패하면 제목 + 링크만 공개, 관리자 검토 목록에 표시

## 4. 관리자 화면
1. **논문 출처**: 기존 출처 화면에 PAPER 종류 필터 (켜기·끄기, 주기, 마지막 수집, 건강 점검)
2. **논문 목록·요약 검토**: 최근 논문, 요약 상태, 다시 요약, 숨기기, 분야 바꾸기, 원문 링크
3. **주간 트렌드**: 분야별 수·증감, 트렌드 단락 초안 고치기·게시·숨기기
4. **연구 분야 관리**: `paper_topic` 추가·이름·순서

## 5. 앱 화면 (초안)
- 위치: **탐색 탭** 안 "새 보안 연구" 묶음 (이번 주 트렌드 카드 1장 + 최근 논문 3건). 새 탭은 만들지 않음 (미결정 5)
- 논문 목록 `/papers`: 분야 칩(서버 데이터), 최신순, 카드 = 한국어 제목, 한 줄 요약, 학회·날짜
- 논문 상세 `/papers/[paperId]`: 한국어 제목, 원문 제목, 저자, 학회, 한 줄 요약, 핵심 3개, 분야, **"공식 출판처에서 보기"** 주 버튼(외부 브라우저), "AI가 초록을 요약했어요. 정확한 내용은 원문에서 확인해요" 안내, 출처 이름. 초록 원문·PDF 보기 없음
- 트렌드 `/papers/trends`: 주간 분야별 수·증감 + 트렌드 단락 + 대표 논문
- 알림: 보내지 않음 (미결정 6)

## 6. 비용 추정 (초안)
- 건수: arXiv 약 70 + ePrint 약 20 = 하루 약 90건 (주말·휴일 적음). 중복·교차 제외 후 약 80건
- 토큰: 1건 입력 약 900(지시 + 제목 + 초록 약 250단어), 출력 약 350 > 하루 입력 약 7만, 출력 약 3만 토큰. 트렌드는 주 1회 분야 10개 x 입력 약 3,000 = 3만 토큰
- 금액: 그때 관리자 AI 설정에 잡힌 모델 단가로 계산 (현재 코드 기본값 중 하나는 `claude-haiku-5-5`). 단가는 이 문서에서 추정하지 않는다
- 외부 API 비용: arXiv·ePrint·Crossref·KCI 무료. OpenAlex 는 쓰지 않음 (쓰면 무료 키 하루 $1 범위)

## 7. 하지 않는 것
- 논문 전문(PDF·본문) 저장·표시·앱 안 열람
- 초록 원문을 화면·API 에 그대로 싣기
- 약관 확인 안 된 출처(Semantic Scholar, DBpia, ScienceON)에서 초록 수집
- 비공식 사본·우회 다운로드 링크
- 논문 내용으로 수치·버전을 만들어 싣기

## 8. 미결정 (사용자 결정)
1. 1차 출처를 arXiv cs.CR + IACR ePrint 두 곳으로 시작할지
2. 국내: KCI 메타데이터(제목·학회지·링크)만 먼저, 초록 요약은 학회지별(정보보호학회 등) 허락 뒤에 켤지
3. 4대 학회(USENIX·S&P·CCS·NDSS): 약관 확인 전까지 제목·링크만 vs 제외
4. 초록 원문 내부 보관: CC0 출처만 재요약용 보관(API 비공개), 나머지는 해시만
5. 앱 위치: 탐색 탭 묶음 vs 별도 탭
6. 알림: 없음 vs 관심 기술과 맞는 논문 주간 묶음 알림
