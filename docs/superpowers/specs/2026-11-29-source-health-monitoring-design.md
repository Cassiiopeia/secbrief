# 출처 수집 이상 자동 감지와 운영자 알림 설계 (#167)

## 1. 목적

출처가 조용히 망가지면(피드 주소 변경, 형식 변경, 차단, 중복 판정 실패) 며칠 동안 소식이 빠져도 알 수 없다.
출처마다 평소 수집 패턴을 기준선으로 삼아 이상을 자동으로 판정하고, 관리자 화면 신호와 운영자 기기 알림으로 알린다.

## 2. 운영 실측 (2026-11-29, 읽기 전용 조회)

| 항목 | 값 |
|---|---|
| collect_run 기록 기간 | 2026-11-23 ~ 2026-11-29 (약 6일, 1,722회) |
| 실패 기록 | 5회: 시간 초과 4회(UBUNTU_USN·NVD 2·DEBIAN_DSA), 배포 중단 1회(REDHAT_RHSA). 모두 1회짜리, 연속 실패 없음 |
| 수집 시도 간격 | 출처마다 최대 간격이 주기 + 1분 이내 (서버가 수집을 멈춘 적 없음) |
| 새 글 사이 최대 간격 | THE_HACKER_NEWS 16.1시간, DAILYSECU 16.1, BLEEPING_COMPUTER 20.1, NVD 12.0, KISA 25.1, CISA_KEV 48.1 |
| 기사 게시 기록 | KISA 1년치(지난 글 채우기), 나머지 대부분 11-16 이후. 게시 시각 정보가 날짜뿐인 출처 다수(KISA 4곳, KEV, DEBIAN, NODEJS: 시간대 1개) |

결론
- 6일 동안 조용히 멈춘 출처는 없다. 실패도 연속 없이 1회씩이다. 따라서 "연속 N회"로 판정해야 오탐이 없다.
- collect_run 은 6일치뿐이라 요일 기준선을 만들기에 짧다. 기준선은 **기사 게시 시각(article.published_at) 최근 8주**로 계산하고, 관찰값은 수집 기록으로 본다.
- 출처마다 게시 빈도 차이가 크다(NVD 하루 약 40건 ~ NODEJS 한 달 1건). 그래서 고정된 "N시간 새 글 0건"으로 판정할 수 없다. 기대 건수(확률)로 판정한다.
- 게시 시각이 날짜뿐인 출처는 시간대 분포를 쓸 수 없다. 시간대 비중은 서로 다른 시각이 6개 이상일 때만 쓰고, 아니면 하루 고르게 나눈다.
- 파싱 실패율·응답 코드·중복 수는 지금 기록하지 않는다. collect_run 에 열을 더한다 (이전 기록은 null, 판정에서 뺀다).

## 3. 구조

```
SB-Domain-Operation (새 모듈, 운영 감시 도메인)
  operation/health   HealthIncident(감지 기록) · HealthCheckRule(대상별 기준)
  operation/alert    OperatorAlertSubscription(알림 받는 기기) · OperatorAlertDispatch(보낸 기록)
  operation/alert/webpush  WebPushSender · 내용 암호화(RFC 8291) · VAPID 서명(RFC 8292)
SB-Application
  application/health          HealthMonitor(감시 항목 인터페이스) · HealthCheckRunner(판정 틱) · HealthIncidentLifecycle(감지·회복 + 검토 큐 근거)
                              HealthReviewKindHandler(검토 큐 처리기: 확인·무시) · HealthCheckRuleService(기준 조정)
  application/health/source   출처 감시 4종 · SourceCollectBaseline(기준선) · 출처 14일 그래프
  application/operatoralert   OperatorAlertChannel(채널 인터페이스) · OperatorAlertNotifier(묶음·쿨다운·상한) · 웹 알림 채널
SB-Web
  web/scheduler/HealthCheckScheduler (10분)
  관리자 화면 /admin/health, /admin/sources/{id}/health, 대시보드 확인할 일, 출처 관리 표
```

확장: 새 감시(AI 예산, 푸시 실패율, 외부 API)는 `HealthMonitor` 구현 빈 하나만 더하면 된다.
판정 결과 저장·쿨다운·알림·관리자 처리는 공통 틀이 맡는다. 새 알림 채널(앱 푸시, 메일)은 `OperatorAlertChannel` 구현 하나다.

## 4. 감시 항목과 판정 규칙

모든 기준의 기본값은 설정 화면 `이상 감지 · 운영자 알림` 묶음(ConfigKey, 변경 이력 남음)에 있다.
출처별로 감시를 끄거나 기준값을 바꾸면 `health_check_rule`에 저장한다 (빈 값 = 기본값).

### 4.1 기준선 (SourceCollectBaseline)

- 기간: 최근 56일 ∩ 그 출처의 첫 게시 이후. 기간이 7일보다 짧으면 "기준선 학습 중"이다.
- 요일별 하루 평균 = (그 요일 건수 + 2 × 전체 하루 평균) / (그 요일 날 수 + 2). 기록이 적은 요일을 전체 평균 쪽으로 당긴다.
- 시간대 비중 = 24 × (그 시간 건수 + 1) / (전체 + 24), 0.2 ~ 3 으로 자른다. 서로 다른 시간이 6개 미만이면 모두 1이다.
- 기대 건수(from, to) = 1시간 칸마다 (그날 요일 평균 / 24 × 그 시간 비중)을 더한 값이다. 서울 시각 기준이다.

### 4.2 출처 멈춤 `SOURCE_STALLED`

- 마지막 활동 = 새 글이나 합친 글이 있던 마지막 수집의 끝난 시각이다. 없으면 그 출처의 마지막 기사 수집 시각을 쓴다.
- 조용한 시간 ≥ max(최소 6시간, 주기 × 3)이고 그동안의 기대 건수 ≥ 기준(기본 5건)이면 이상이다.
  기대 5건을 하나도 받지 못할 확률(푸아송)은 약 0.7%다.
- 학습 중이어도 조용한 시간 ≥ 최대 대기 시간(기본 720시간, 0이면 끔)이면 이상이다.
- 기대 건수가 기준의 2배를 넘으면 심각(CRITICAL)이다.

### 4.3 수집 실패 반복 `SOURCE_COLLECT_FAILING` (응답 코드)

- 형식 오류(FEED_PARSE_ERROR)와 배포 중단(COLLECT_INTERRUPTED)을 뺀 실패가 연속 N회(기본 3회)면 이상이다.
- 24시간 안에 6회 이상 시도했는데 실패율이 max(50%, 14일 기준 실패율 + 30%p) 이상이면 이상이다 (드문드문 실패).
- 요약에는 마지막 응답 코드(예: 403)나 실패 원인 종류를 싣는다.

### 4.4 형식 변경 의심 `SOURCE_FORMAT_CHANGED` (파싱 실패율)

- 형식 오류(FEED_PARSE_ERROR)가 2회 연속이면 이상이다 (심각).
- 304가 아닌 최근 성공 3회의 못 읽은 항목 비율(정규화 실패 / 받은 항목)이 기준(기본 50%) 이상이면 이상이다.
- 받은 항목이 최근 3회 모두 0개인데, 14일 기준 기록 10회 이상에서 한 번도 0개였던 적이 없으면 이상이다
  (NVD처럼 원래 0개가 흔한 출처는 데이터가 스스로 걸러 준다).

### 4.5 새 글 폭증·중복 의심 `SOURCE_SURGE` (중복률)

- 최근 6시간 새 글 ≥ 최소(기본 30건)이고 기대 건수 × 배수(기본 5배) 이상이면 이상이다. 학습 중이거나 첫 수집 24시간 안이면 보지 않는다.
- 최근 6시간에 수집한 글 중 같은 출처 30일 안의 기존 글과 제목이 같은 글이 5건 이상이고 절반 이상이면 이상이다 (중복 판정 실패).

## 5. 감지 기록과 운영자 처리 (공통 검토 큐 #168)

- 감지 원천 데이터: `health_incident` (이상 1번 = 1행). 감시 항목 code + 대상 + 처음·마지막 감지 + 회복 시각 + 알림 시각. 처리 상태는 갖지 않는다.
- 운영자가 처리할 항목: 공통 검토 큐 종류 `OPERATION_HEALTH` (V0.18.3 review_kind 행). 감지 기록 1건 = 검토 대상 1개 (대상 키 `incident-{id}:{감시}:{대상}`), 근거 = 날짜별 이상 판정 횟수, 1회부터 추천.
- 처리기 `HealthReviewKindHandler`: 확인(알림 멈춤, 회복하면 회복 알림), 무시(공통, 1일: 기한 뒤 아직 이상이면 다음 근거 때 큐가 다시 대기로).
- 회복: 정상 판정이 20분 이어지면 감지 기록을 닫고, 아직 대기인 검토 대상은 시스템이 `recover` 로 처리한다 (처리 기록 남음).
- 알림 대상: 진행 중 + 검토 대상이 대기 + 쿨다운 지남.
- 처리 기록·감사는 공통 큐(review_action_log, admin_audit_log `HEALTH_ALERT_ACKNOWLEDGE`·`REVIEW_ITEM_IGNORE`). 기준 조정·알림 기기는 `HEALTH_RULE_UPDATE`, `OPERATOR_ALERT_DEVICE_*`.
- 원문 변경 추적 실패(#153)는 `SOURCE_CHANGE_TRACKING_FAILING` 감시 항목으로 같은 판정(AdminSourceChangeService)을 재사용한다. 대시보드는 #153 신호가 따로 있다.

## 6. 운영자 알림

### 6.1 채널 선택: 관리자 웹 알림(Web Push)

| 기준 | 앱 기기 푸시 연결 | 관리자 웹 알림 (선택) |
|---|---|---|
| 등록 방법 | 앱에 숨은 등록 화면·코드가 필요 > 앱 수정·스토어 심사 | 관리자 화면에서 "이 기기에서 받기" 한 번 |
| 개인정보 | 익명 앱 기기를 관리자와 묶음 | 관리자 계정 + 브라우저 구독 주소만, 앱 사용자 데이터와 분리 |
| 비밀값 | 기존 Expo | VAPID 키를 서버가 만들어 설정 저장소에 암호화 저장 (새 외부 비밀값 없음, application-prod.yml 추가 없음) |
| 도달 | iOS·Android 앱 | 데스크톱 Chrome·Edge·Firefox·Safari, Android Chrome, iOS는 홈 화면에 추가한 경우 |

- 알림 내용은 RFC 8291(aes128gcm)로 암호화해 푸시 서비스가 읽지 못한다. 내용은 출처 이름과 이상 종류뿐이다.
- 구독 주소는 푸시 서비스 호스트 허용 목록(application.yml)만 받는다 (서버가 임의 주소를 부르지 않게).
- 앱 푸시가 필요해지면 `OperatorAlertChannel` 구현을 하나 더한다.

### 6.2 과다 알림 방지

- 한 틱(10분)의 새 감지·재알림·회복을 **한 통으로 묶는다**.
- 같은 항목 재알림은 쿨다운(기본 360분) 뒤에만, 확인·무시한 항목은 보내지 않는다.
- 회복 후 쿨다운 안에 다시 감지되면 알림 시각을 물려받아 바로 보내지 않는다 (깜빡임 방지).
- 한 시간 상한(기본 6통)을 넘으면 다음 틱으로 미룬다.

## 7. 데이터 (V0.18.3: #163 V0.18.0, #165 V0.18.1, #164 V0.18.2 다음)

- `collect_run` 열 추가(전부 null 허용, 이전 서버는 모르는 열이라 건드리지 않음): `fetched_count`, `rejected_count`, `duplicate_count`, `merged_count`, `http_status`.
- 새 표: `health_incident`, `health_check_rule`, `operator_alert_subscription`, `operator_alert_dispatch` + review_kind 행 `OPERATION_HEALTH`.
- 배포 전환 중 이전 서버: 새 표를 읽지 않고, collect_run 새 열은 null 로 남긴다. 판정은 null 기록을 뺀다.

## 8. 관리자 화면

- 대시보드 확인할 일: 공통 검토 큐 "검토할 일"에 함께 셈 (#150의 "24시간 서버 오류"와 겹치지 않음).
- `/admin/health` 이상 감지: 진행 중·최근 7일 회복 기록(처리 상태 배지, 확인·무시는 `/admin/reviews/OPERATION_HEALTH`), 운영자 알림 기기(이 기기 등록·해제·시험 알림), 최근 보낸 알림, 감시 항목과 기본 기준.
- 출처 관리 표: 출처마다 감지 상태 배지 + "상태 보기".
- `/admin/sources/{id}/health`: 최근 14일 그래프(새 글·기대 건수·실패·못 읽은 항목, admin-chart-theme.js 색), 요일별 기준선, 감시 항목별 지금 판정, 출처별 기준 조정, 감지 기록.

## 9. 하지 않는 것

- 메일·메신저 채널 (비밀값이 필요해지면 그때 application-prod.yml 에 둔다)
- 출처 자동 끄기 (사람이 판단)
