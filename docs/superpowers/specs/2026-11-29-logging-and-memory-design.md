# 로그 관리 정리 · 관리자 로그 조회 · 메모리 최적화 설계 (#150)

## 1. 운영 실측 (2026-11-29, secbrief-back-blue, 42시간 가동)

| 항목 | 값 |
|---|---|
| 컨테이너 메모리 | 628MiB (NAS 17.4GiB 중 3.5%), JVM RSS 612MB, 최고 RSS(VmHWM) 826MB |
| 컨테이너 메모리 상한 | 없음 (`HostConfig.Memory=0`) |
| JVM 힙 상한 | 4.4GB (호스트 17.4GB × 기본 25%), 처음 280MB, G1 |
| 스레드 | 50 |
| NAS 메모리 | 전체 17.8GB, 사용 13.1GB, available 2.7GB, 스왑 사용 667MB |
| docker 로그 | json-file, max-size 20m × 5 (이미 로테이션). 42시간 908줄·159KB (하루 약 500줄) |
| 지난 컨테이너 로그 보관 | `/volume1/projects/secbrief/backend/logs/*.log.gz` 128KB, 30일 정리 |
| 파일 로그 | 없음 (콘솔만) |
| 수준별 | INFO 877, WARN 14, ERROR 0, 스택 추적 0 |
| 시끄러운 로거 1위 | `ArticleCollectService` 587줄(65%). 그중 `new=0, merged=0` 536줄(59%), `not modified` 21줄 |
| 그다음 | `ArticleSearchService` 120, `ArticleSummaryProcessService` 48, 긴급 알림·임베딩·제목 AI 각 29 |
| 반복 경고 | `[exception] rejected 404 : RESOURCE_NOT_FOUND` 이미지 8·알림 3·기사 1, 수집 실패 NVD 502 1 |
| 민감값 노출 | Bearer 0, Expo 푸시 토큰 0, 이메일 0, AI 키 0, password= 0, key/secret= 0, JDBC 비밀번호 0 |

## 2. 로그 관리

- **단일 원본**: `server/SB-Web/src/main/resources/logback-spring.xml`. 값(폴더·인스턴스·크기·보관)은 `application.yml secbrief.logging.*`.
- **콘솔**(docker logs): `시각 수준 [requestId] [스레드] 로거 : 메시지` + 스택 40줄.
- **파일**(관리자 화면용): `{directory}/{instance}/secbrief.log`, JSON 한 줄(`ts, level, logger, thread, requestId, instance, message, errorType, exception`).
  날짜·20MB마다 `secbrief.yyyy-MM-dd.N.log.gz`, 30일·인스턴스당 300MB 상한. 비동기 쓰기(대기열 2048, 막지 않음).
  운영 폴더 `/mnt/logs/app`(호스트 볼륨)이라 blue·green 이 서로의 로그를 읽고, 폴더가 인스턴스마다 따로라 같은 파일을 쓰지 않음.
- **요청 id**: `RequestIdFilter` (모든 경로, 가장 먼저). `X-Request-Id` 가 `[A-Za-z0-9._-]{1,64}` 면 그 값, 아니면 UUID. MDC 키 `requestId`, 응답 헤더로 돌려줌.
- **민감값 가림**: `SensitiveLogMasker` 한 곳. 쓸 때(`%maskedMessage`, `%maskedException`, JSON) + 관리자 화면에서 읽을 때 한 번 더.
- **폭주 요약**: `RepeatedLogSuppressionFilter` — 같은 로거·메시지 틀의 WARN 이상은 60초마다 5건, 나머지는 `[log suppress] repeated : suppressed=N` 1줄.
- **수준**: 라이브러리 로거는 시끄럽지 않아 INFO 유지. 수집 "새 글 없음"·"변경 없음" 줄을 DEBUG 로 (하루 로그 약 60% 감소).
- **인스턴스 이름**: 배포 워크플로가 `-e SECBRIEF_INSTANCE=blue|green`.

## 3. 관리자 로그 화면 (`/admin/logs`)

- 탭 2개: 로그 보기(기본 1시간·INFO 이상), 오류 묶음(기본 24시간·WARN 이상).
- 거르기: 빠른 기간(1h·6h·24h·7d) 또는 시작·끝, 최소 수준, 인스턴스, 로거 포함 글, 요청 id, 검색어(메시지·스택).
- 읽기: 파일을 한 줄씩 훑음. 기간 밖 파일은 이름 날짜·수정 시각으로 건너뜀. 최신 100건만 쥐는 힙(PriorityQueue)으로 메모리 고정.
  상한: 기간 7일, 읽는 줄 200만, 묶음 300개(화면 50), 내려받기 20만 건.
- 이전 기록 더 보기: 지금 쪽의 가장 오래된 시각을 다음 기간 끝(`before`)으로. 같은 밀리초에 쪽 경계가 걸린 줄은 빠질 수 있음.
- 오류 묶음: 수준·로거·예외 종류·숫자를 `#` 로 바꾼 메시지 틀별 건수, 처음·마지막, 인스턴스, 최근 요청 id.
- 내려받기: 같은 거르기 그대로 `.log`·`.gz` 를 응답에 바로 씀. 관리자 기록 `LOG_DOWNLOAD`(기간·수준·인스턴스·거르기 유무, 검색어 자체는 남기지 않음).

## 4. 메모리

로컬 측정: 같은 jar, `-XX:MaxRAM=17836m`(NAS 기본값 재현), 공개 API 6종 × 2000요청(동시 20) 뒤 NMT.

| 항목 | 전 (기본) | 후 |
|---|---|---|
| JVM 옵션 | 없음 (G1, 힙 상한 4.4GB) | `-Xms64m -Xmx384m -XX:MaxMetaspaceSize=256m -XX:ReservedCodeCacheSize=128m -XX:MaxDirectMemorySize=64m -Xss512k -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` |
| NMT committed 합계 | 822MB | 537MB (-35%) |
| GC 부가 메모리 | 62MB | 0.8MB |
| 스레드 | 82 | 48 |
| RSS (macOS) | 400MB | 192MB |
| 처리량 (req/s) | 145~237 | 157~200 (차이 없음 범위) |
| 전체 GC 뒤 살아 있는 힙 | 70MB | - |

- G1 → SerialGC: 4코어·작은 힙·적은 요청에서 G1 부가 메모리(remembered set 등)가 대부분 낭비. 같은 부하에서 처리량 차이 없음.
- 컨테이너 상한 `--memory 1g`(워크플로 `CONTAINER_MEMORY_LIMIT`): 힙 384MB + 비힙(메타스페이스 약 110MB, 코드 약 60MB, 스레드) 여유. 전환 중 두 색이 함께 떠도 2GB.
- Tomcat 스레드 최대 200 → 50, 최소 10 → 5. Hikari 쉴 때 연결 10 → 2 (최대 10 유지).
- 코드 조사: 임베딩 캐시(최대 1만 건·약 40MB, 이미 상한), AI 키 상태·클라이언트 캐시(키 수만큼), 공지 발송의 기기 전체 읽기(기기 수 비례, 지금 규모 문제 없음). 무한 Map 캐시 없음.

## 5. 앱 (발견 사항만)

- 기사 이미지 `expo-image cachePolicy="disk"` — 메모리 캐시를 쓰지 않음. 주제 커버 27장 960×480 webp(832KB). 손댈 것 없음.
- 무한 목록 `useInfiniteQuery` 에 `maxPages` 없음: 오래 내리면 쪽이 계속 쌓임 → #142(FlashList·쿼리 캐시)에서 다룸.
- 앱 진단 로그 링버퍼는 의견 보내기 작업에서 상한과 함께 만듦.

## 6. 배포 주의

- Dockerfile ENTRYPOINT 가 `sh -c "exec java $JAVA_OPTS -jar app.jar"` 로 바뀜. 헬스체크·종료 신호는 그대로(java 가 PID 1).
- 새 색만 새 옵션으로 뜸. 메모리 상한 1g 에서 기동 실패하면 헬스체크 타임아웃으로 구 색이 계속 서비스(블루그린 그대로).
- `--memory-swap` 은 커널이 스왑 계정을 지원하지 않으면 경고만 내고 무시됨.
- 배포 뒤 확인: `docker stats`, `/admin/logs` 에 blue·green 폴더, `X-Request-Id` 응답 헤더.

## 7. 하지 않는 것

- 외부 로그 수집기(ELK·Loki) 도입, JSON 콘솔 로그(docker logs 가독성 유지), 운영 서버 설정 직접 변경.
