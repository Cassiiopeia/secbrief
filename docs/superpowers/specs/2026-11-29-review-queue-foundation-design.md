# 공통 검토 큐 기반 (#168) + 첫 사용처 검색 실패 검색어 (#166) 설계

- 날짜: 2026-11-29
- 이슈: #168 (기반), #166 (첫 새 사용처)
- 상태: 사용자 전체 위임 ("개선할 거 개선하고 확장성 있게 최대한 다") — 승인 재요청 없이 진행
- 형식: `coding-conventions.md` 4.2 공통화 설계안

## 1. 반복 패턴 조사

| 무엇 | 어디 (지금 / 곧) | 어떻게 반복되나 |
|---|---|---|
| 자동 감지 후보 저장 (종류 + 비교 이름 유일 + 처음·마지막 본 때) | #144 `catalog_proposal` / #163 보도 묶음, #164 요약 품질, #165 알림 오탐, #166 검색어, #167 출처 이상 | 기능마다 표 1개 + JPA 엔티티 1개 |
| 상태 enum (대기·처리·무시) | #144 `CatalogProposalStatus` (PENDING·APPROVED·MERGED·IGNORED) | 기능마다 enum 1개, "처리 결과"와 "상태"가 섞임 |
| 근거 (기사 연결·수·예시 제목) | #144 `catalog_proposal_article` + 관리자 SQL 의 예시 제목 하위 질의 | 기능마다 연결 표 + 같은 하위 질의 |
| 추천 기준 (근거 3건 이상) | #144 `AdminProposalRow.HIGHLIGHT_ARTICLE_COUNT = 3` 코드 상수 | 기능마다 상수 |
| 처리 (대기 확인 > 동작 > 결과 표시 > 감사) | #144 `AdminClassificationService.approve/merge/ignore` + 컨트롤러 감사·안내·거부 | 기능마다 서비스 3개 + 컨트롤러 3개 + 같은 try/catch |
| 관리자 표 (대기 표·처리 메뉴·최근 처리 표) | #144 `classification.html` 의 표 2개와 `<details>` 처리 메뉴 | 기능마다 템플릿 사본 |

5개 기능이 이 모양을 그대로 복사할 예정이라 (3곳째 규칙) 지금 공통 지점으로 뺀다.

## 2. 계층 (모듈·폴더)

```
SB-Common  common/review/              모든 큐가 같이 쓰는 저장·상태·기록·처리 틀 (도메인 모름)
  ReviewKind (review_kind)             종류 = 서버 데이터: 이름·근거 이름·단위·추천 기준·무시 기한·근거 보관 기간·전용 화면
  ReviewItem (review_item)             대상 1개: 종류 + 대상 키(정규화, 종류 안 유일) + 상태 + 처리 결과
  ReviewItemStatus                     상태 3개: PENDING 대기, RESOLVED 처리, IGNORED 무시 (무시 기한)
  review_item_evidence (SQL)           근거: 기사 근거(기사 id) / 횟수 근거(키 + 횟수 + 예시 글, 개인 식별 없음)
  ReviewActionLog (review_action_log)  처리 기록 (누가·무엇을·결과·설명, 다시 올림 포함)
  ReviewSignal · ReviewEvidence        "이 대상에 근거 1건" 입력
  ReviewItemRecorder                   근거 기록 (원자적 upsert, 무시 기한 지나면 다시 대기)
  ReviewKindHandler                    종류별 처리기 확장 지점 (동작 목록 + 동작 실행)
  ReviewAction · ReviewActionField     처리 메뉴 정의 (폼 칸·확인 문구·결과 이름·감사 동작)
  ReviewQueueService                   처리 1건: 대기 확인(잠금) > 무시 or 처리기 > 결과 표시 > 처리 기록 > 감사
  ReviewQueueQueryService              관리자 조회: 종류별 대기·추천 수, 대기·처리 목록 + 근거 예시, 처리 기록, 메뉴 조립
  ReviewEvidenceRetentionService       근거 보관 기간 정리 (종류 데이터 기준)

SB-Domain-Advisory
  catalog/proposal/CatalogProposalRecorder     분류 후보 > 공통 기록 (어댑터, 종류 code 이어 붙이기)
  search/CatalogSearchExpansion                검색어 > 카탈로그 제품·분야 별칭 넓히기 (분류와 같은 isNamedAs·match_terms)
  search/ArticleSearchService                  + 별칭 넓히기, countKeywordMatches (처리 뒤 결과 수 확인)

SB-Application
  review/catalog/CatalogReviewKindHandler      분류 후보 3종 (주제·분야·제품): 승인·합치기·무시
  review/search/SearchMissReviewKindHandler    검색 실패 검색어: 별칭 추가·제품 추가·무시 + 처리 뒤 검색 확인
  search/SearchQueryNormalizer · SearchQueryStatsCounter · SearchQueryStatsFlushService
                                               검색어 정규화·개인정보 거르기·메모리 집계·저장·큐 근거 (#166, 검색 API 가 결과 수와 함께 부름)
  admin/search/AdminSearchQueryService         인기 검색어·실패율

SB-Web
  admin/controller/AdminReviewController       /admin/reviews (검토할 일), /admin/reviews/{kind} (공통 목록), 처리 POST 1곳
  admin/controller/AdminSearchQueryController  /admin/search-queries (인기 검색어·실패율 + 큐)
  templates/admin/fragments/review-queue.html  공통 조각: 대기 표, 처리 메뉴, 처리한 표, 처리 기록, 종류 카드
  scheduler/SearchQueryFlushScheduler, ReviewEvidenceRetentionScheduler
```

의존 방향은 그대로다 (Common ← Domain ← Application ← Web). 공통 틀은 기사·카탈로그를 모른다.
기사 근거는 `article_id` 숫자 칸 하나로만 안다 (DB FK 로 기사 삭제 시 같이 지움).

## 3. 새 공통 컴포넌트가 한 번에 처리하는 것

| 컴포넌트 | 한 번에 처리 |
|---|---|
| `review_kind` 행 | 종류 추가 = 행 1개 (하드코딩 없음). 이름·배지 이름·근거 이름("근거 기사"/"실패 검색")·단위("건"/"회")·추천 기준·무시 기한(일, 비우면 영구)·근거 보관(일, 비우면 계속)·전용 화면 주소·켜기·순서 |
| `ReviewItemRecorder.record(signal)` | 대상 upsert (동시 요청 안전) > 근거 upsert (기사 근거는 한 번만, 횟수 근거는 더함) > 근거 수 더하기 > 무시 기한이 지난 무시 대상은 다시 대기 + 처리 기록 |
| `ReviewKindHandler` | 종류별 동작 목록과 실행만. 대기 확인·잠금·무시·결과 표시·처리 기록·감사·안내·거부는 공통이 함 |
| `ReviewQueueService.process` | 대기 확인(행 잠금, 이중 처리 막기) > 무시면 종류의 기한으로 무시 / 아니면 처리기 > 결과 표시 > 처리 기록 > 감사 |
| `review-queue.html` 조각 | 대기 표(추천 배지·나온 곳·종류(선택)·근거 수·예시(선택)·마지막 본 때·처리 메뉴), 처리 메뉴(동작마다 폼 + 확인 창, 열리면 표 감싸개가 메뉴를 자르지 않음 #176), 처리한 표, 처리 기록 표, 종류 카드 |
| `/admin/reviews` | 켜진 종류 전부의 대기·추천 수 + 바로 가기 + 최근 처리 기록. 대시보드 "검토할 일 N건" 신호 1개 |

### 다른 큐가 붙는 방법 (예: #164 요약 품질 의심)

```java
// 1) V0.x 마이그레이션: insert into review_kind (code, name, short_name, evidence_label, evidence_unit, recommend_evidence_count, ignore_days) values ('SUMMARY_QUALITY', ...);
// 2) 감지 지점: reviewItemRecorder.record(ReviewSignal.of("SUMMARY_QUALITY", "article:" + id, title, "AI", ReviewEvidence.ofArticle(id)));
// 3) 처리기: @Component class SummaryQualityReviewKindHandler implements ReviewKindHandler { getKindCode() / getActions() / handle(...) }
// 4) 화면: 전용 화면이 없으면 /admin/reviews/SUMMARY_QUALITY 가 공통 조각으로 그대로 보여 줌
```

## 4. 이름 표

| 지금 이름 | 바꿀 이름 | 이름만 보고 알 수 있는 것 |
|---|---|---|
| `catalog_proposal` | `review_item` (kind_code `CATALOG_TOPIC`·`CATALOG_FIELD`·`CATALOG_PRODUCT`) | 검토 대상 1개, 종류는 데이터 |
| `catalog_proposal_article` | `review_item_evidence` (`article:{id}` 근거) | 대상의 근거 |
| `CatalogProposalStatus` (4값) | `ReviewItemStatus` (3값) + `resolution_action` (`approve`·`merge`·`ignore`) | 상태와 처리 결과를 나눔 |
| `normalized_name` | `target_key` | 종류 안 유일한 대상 키 |
| `source` (AI·SUBJECT) | `origin` | 근거가 처음 나온 곳 (종류별 이름은 처리기가) |
| `resolved_code` | `resolved_target` | 처리 결과 대상 (코드·`PRODUCT:apache` 등) |
| `AdminProposalRow.HIGHLIGHT_ARTICLE_COUNT` | `review_kind.recommend_evidence_count` | 추천 기준은 종류 데이터 |
| `CATALOG_PROPOSAL_NOT_FOUND`·`..._ALREADY_RESOLVED` | `REVIEW_ITEM_NOT_FOUND`·`REVIEW_ITEM_ALREADY_RESOLVED` (문구 같음) | 모든 큐 공통 거부 |
| `AdminClassificationService.approve/merge/ignore` | `CatalogReviewKindHandler` + `ReviewQueueService.process` | 종류별 동작 / 공통 처리 |
| `/admin/classification/proposals/{id}/{approve,merge,ignore}` | `/admin/reviews/items/{id}/actions/{action}` (+ `returnTo`) | 처리 POST 한 곳 |

감사 동작 이름(`CATALOG_PROPOSAL_APPROVE`·`MERGE`·`IGNORE`)과 대상 id(후보 id), detail 글은 그대로 둔다 (동작 정의가 감사 동작을 가짐).
옮긴 후보는 id 를 그대로 옮겨 지난 감사 기록의 대상 id 와 맞는다.

## 5. 적용 범위: #144 데이터·동작 유지와 배포 전환

### 선택: 마이그레이션으로 옮기고 + 이전 표에 미러 트리거 (뷰·어댑터 아님)

배포는 Blue-Green 이라 전환 중 이전 버전(v0.11~) 컨테이너가 계속 AI 결과를 기록한다 (메모리: 전환 중 이전 코드가 먼저 수집함).

| 방법 | 이전 서버 | 새 서버 | 판단 |
|---|---|---|---|
| 표 이름 바꾸기·지우기 | `catalog_proposal` 이 없어 AI 결과 기록 실패 (트랜잭션 롤백 > AI 결과까지 잃음) | 정상 | 탈락 |
| 이전 표를 뷰로 | 뷰 + `on conflict` · JPA 갱신이 자동 갱신 뷰 조건(식 칸 없음)을 못 맞춤 | 정상 | 탈락 (위험) |
| 어댑터 (저장은 `catalog_proposal` 그대로) | 정상 | 저장소 2벌이 영구히 남음 (공통 틀의 목적과 반대) | 탈락 |
| **복사 + 이전 표 미러 트리거** | 이전 표에 계속 씀 (깨지지 않음) | `review_*` 만 읽고 씀. 이전 서버가 쓴 후보·근거 기사는 트리거가 `review_*` 에 더함 (잃지 않음) | **채택** |

- `V0.17.0` 이 `catalog_proposal` > `review_item` (id 그대로), `catalog_proposal_article` > `review_item_evidence` 로 복사하고, 두 표에 `after insert`(후보는 `last_seen_at` 갱신도) 트리거를 단다.
- 전환 중 이전 서버 관리자 화면에서 처리한 결과는 옮기지 않는다 (몇 분 사이, 관리자 1명이라 실제로 생기지 않음). 이전 서버가 AI 지시문에 싣는 대기 후보 이름은 이전 표 기준이라 잠깐 낡을 수 있다 (분류 결과에는 영향 없음).
- 이전 표·트리거 삭제는 다음 배포(V0.18 이상)에서 한다 — 후속 이슈로 남긴다.
- 적용된 마이그레이션(V0.11.0)은 건드리지 않는다.

### 동작 고정

- `AdminClassificationProposalPageTest` (새로 만듦, 옮기기 전 코드에서 먼저 통과 확인): 대기 표 겉모습(추천·나온 곳·근거 수·기본 코드·종류별 칸·합칠 항목·확인 문구), 숫자 카드, 종류 필터, 합치기·무시 안내 문구, 감사 동작·대상 id·detail, 최근 처리 표, 다시 처리 거부 문구. 옮긴 뒤에는 후보 id 를 찾는 SQL 과 처리 POST 주소만 바뀐다.
- `CatalogProposalFlowTest`: 같은 이름 하나로 모음 > 승인 재분류 > 승인 이름은 별칭 > 무시 후 근거만 더함 > 합치기 재분류. 처리 호출과 상태 SQL 만 공통으로 바뀐다.
- 그 밖에 바뀌는 것 없음: 분류 현황 화면 겉모습, 안내 문구, 승인 순서 500, 재분류 방식(주제는 바로, 분야·제품은 분류 틱), AI 지시문 대기 이름 10개(근거 많은 순).

## 6. 검색 실패 검색어 (#166)

### 신호와 개인정보

- 검색 1건마다 메모리 카운터에 (서울 날짜, 검색어 키) 칸의 검색 수·0건 수·바로 다시 검색 수를 더한다. 1분마다 저장 (이용 집계 `ApiUsageCounter` 와 같은 방식, 요청 경로에서 DB 안 씀).
- 검색어 키 = `CatalogNameNormalizer` (분류 별칭 비교와 같은 값: 소문자, 공백·가운뎃점·-·_·. 제거). 보이는 표기는 소문자 + 공백 하나로 줄인 값만 저장. 원문 그대로는 저장하지 않는다.
- 저장하지 않는 검색어 (개인 식별 가능성): 메일 주소, 전화번호처럼 숫자가 9자리 넘게 이어지는 값(CVE 번호 제외), IPv4 주소. 세지도 않는다.
- 기기·IP·시각(날짜보다 잘게)은 남기지 않는다. 보관은 `review_kind.evidence_retention_days` (검색 실패 종류 90일) 한 곳이 일별 집계와 큐 근거 둘 다의 상한이다.
- **바로 다시 검색**: 앱이 같은 검색 화면에서 30초 안에 이어 찾을 때 앞 검색어를 `previousQuery` 로 보낸다 (선택 값, 이전 앱은 안 보냄). 서버는 두 키가 서로 앞부분이면 입력 중으로 보고 세지 않는다 ("아파" > "아파치"). 앞 검색어 칸의 "바로 다시 검색" 수를 더한다.

### 큐

- 종류 `SEARCH_MISS`: 근거 = 날짜 칸 (`day:2026-11-29`, 그날 0건 + 바로 다시 검색 횟수), 예시 = 보이는 표기. 추천 기준 3회, 무시 30일, 근거 보관 90일.
- CVE 번호 검색어는 큐에 올리지 않는다 (별칭으로 고칠 수 없음, 집계에는 남음).
- 처리 동작 3개 + 확인:
  1. **별칭 추가**: 기존 제품·기술 분야를 골라 그 항목의 분류 낱말(`catalog_tag.match_terms`)에 검색어를 더함 — 분류 카탈로그와 같은 원본 (`AdminCatalogTagService.addMatchTerm`).
  2. **카탈로그 제품 추가**: 새 제품(code·이름·분야·묶음)을 만들고 검색어를 첫 별칭으로.
  3. **무시**: 30일 동안 다시 올리지 않음.
  - 처리 뒤 같은 검색어로 글자 일치 검색을 바로 돌려 결과 수를 안내·처리 기록에 남김 ("이제 이 검색어로 소식 N건이 나와요").
- 검색이 별칭을 쓰게: 검색어가 카탈로그 제품·분야의 이름·짧은 이름·code·강한 낱말과 같으면 (분류와 같은 `isNamedAs`), 글자 일치 조건에 그 항목의 `product_code`·`field_code` 기사와 제품 이름·강한 낱말(3자 이상, 8개까지)을 더한다. 검색어가 아무 항목도 가리키지 않으면 지금 검색과 같다.

### 관리자

- `/admin/search-queries`: 기간(7·30일) 검색 수·0건 비율·바로 다시 검색 비율 숫자 카드, 인기 검색어 표(검색 수·0건·실패율), 실패 많은 검색어 표, 큐(공통 조각) + 최근 처리.
- 사이드바 "검색어" + "검토할 일", 대시보드 확인할 일에 "검토할 일 N건 (추천 M건)".

## 7. 규칙 테스트 (`docs/architecture/rules`)

| 규칙 | 금지 | 예외 (명시 목록) |
|---|---|---|
| `review-status-enum-single-source` | 대기·무시 상태 enum (`PENDING` 과 `IGNORED`·`DISMISSED`·`REJECTED` 를 같이 가진 enum) 을 공통 밖에 만듦 | `ReviewItemStatus` (exclude) |
| `review-queue-table-single-source` | 마이그레이션에 `review_` 아닌 후보·큐 표 (`*proposal*`·`*candidate*`·`*_queue`) 생성 | `V0.11.0` (이미 적용, 옮기는 중) |
| `review-entity-table-single-source` | JPA `@Table` 이름이 후보·큐 표 | 없음 |
| `review-actions-through-common-fragment` | 관리자 템플릿이 `.../ignore`·`/approve`·`/merge` 로 직접 POST | 공통 조각 `review-queue.html` (exclude) |

#163·#167 이 병합되며 자기 표·enum 을 만들면 이 규칙에 걸린다 — 그 작업에서 이 틀로 옮기거나, 옮길 때까지 `.allow` 에 이유와 함께 넣는다.

## 8. 하지 않는 것

- 처리 동작의 일반 워크플로 엔진(단계·담당자·기한 알림)은 만들지 않는다. 대기 > 처리/무시 한 단계만.
- 처리기 플러그인 동적 로딩 없음 — 스프링 빈 등록만.
- 검색 기록을 기기·사용자별로 남기지 않는다. 검색 자동 완성·추천 검색어는 범위 밖.
- 처리한 대상에 새 근거가 와도 다시 대기로 올리지 않는다 (무시 기한만 다시 올림). 필요하면 종류 데이터 칸으로 나중에 더함.
- 앱 화면은 바꾸지 않는다. 검색 요청에 `previousQuery` 만 더한다.
- 이전 `catalog_proposal` 표 삭제는 다음 배포.
