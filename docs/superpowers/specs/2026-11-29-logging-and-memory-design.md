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
- **요청 id**: `RequestIdFilter` 하나 (#149 의견 보내기와 합침, 모든 경로, 가장 먼저). `X-Request-Id` 가 `[A-Za-z0-9-]{8,64}` 면 그 값, 아니면 UUID. MDC 키 `requestId`, 응답 헤더로 돌려줌.
  실패(4xx·5xx)·3초 넘는 요청만 `[http] 상태 메서드 경로 : ms` 한 줄. 형식·헤더는 `common.logging.RequestIdFormat`, MDC 키는 `LogMdcKeys` 한 곳.
  제보 상세의 요청 id 옆 「로그」 버튼 > 서버 로그 화면(그 요청만, 최근 7일). `logging.pattern.correlation` 은 logback-spring.xml 이 대신해 지움.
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
| JVM 옵션 | 없음 (G1, 힙 상한 4.4GB) | `-Xms64m -Xmx512m -XX:MaxMetaspaceSize=256m -XX:ReservedCodeCacheSize=128m -XX:MaxDirectMemorySize=64m -Xss512k -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` |
| NMT committed 합계 (일반 부하) | 822MB | 537MB (힙 384MB 때, -35%) |
| GC 부가 메모리 | 62MB | 0.8MB |
| 스레드 | 82 | 48 |
| 처리량 (req/s) | 145~237 | 157~200 (차이 없음 범위) |

### 4.1 힙 여유 확인 (최대 부하)

운영 실측(2026-11-29): 기사 1,723건(180일 안 1,506), 임베딩 1,509건, 차원 768(`embeddinggemma`), DB 연결 쉬는 것 10개.

| 메모리 차지 | 계산 |
|---|---|
| 기사 임베딩 캐시 (지금) | 1,506 × 768 × 4B = 4.6MB |
| 1년 뒤 (기사 4만 건) | 캐시 상한 1만 건·180일 (`ArticleEmbeddingIndex`) > 1만 × 768 × 4B = 31MB (1024차원 모델이면 41MB). 상한이 없다면 4만 × 768 × 4B = 123MB |
| 캐시 전체 다시 읽기 (6시간마다) | 새 캐시 31MB + 옛 캐시 31MB 동시 + JDBC 행 버퍼 약 88MB (실측 `[B` 88MB) |
| 질의 임베딩 캐시 | 2천 × 768 × 4B = 6MB |
| 기사 이미지 응답 캐시 | 32MB 상한 (`ArticleImageQueryService`) |
| 기사 이미지 줄이기 (800px) | 고치기 전 디코드 최대 3199² × 4B = 41MB/장 > 고친 뒤 1600² × 4B = 10MB/장 |
| 공지 이미지 줄이기 (1200px) | 고치기 전 디코드 최대 4799² × 3~4B = 69~92MB/장 > 고친 뒤 2400² × 4B = 23MB/장 |
| width 사본 (240·480) | 저장본 800px 디코드 2.5MB/장 |

**발견한 문제 (#150 에서 고침)**: 건너뛰며 읽기 간격을 내림(`긴 변 / (목표×2)`)으로 계산해 목표의 2배를 조금 넘는 그림(예: 4799px > 1200px)을 통째로 디코드했고, 동시 장 수 제한이 없었음.
4799px 공지 이미지 4장을 동시에 올리면 힙 384MB·512MB 모두 `OutOfMemoryError` 로 서버가 꺼짐(살아 있는 힙 436MB).
> 간격을 올림(`Math.ceilDiv`)으로 바꿔 디코드를 목표 2배 이하로, 동시에 줄이는 장 수를 2장(`Semaphore`)으로.

최대 부하 (임베딩 9,924건 적재 + 4799px 공지 이미지 동시 4 × 5장 + 검색 동시 20 × 100건):

| | 고치기 전 384MB | 고치기 전 512MB | 고친 뒤 384MB | 고친 뒤 512MB |
|---|---|---|---|---|
| 결과 | 5초 만에 OOM 종료 | 9초 만에 OOM 종료 | 20장 모두 저장 | 20장 모두 저장 |
| 전체 GC 뒤 살아 있는 힙 최대 | - | 436MB | 220MB | 223MB |
| 전체 GC 횟수 · 최장 멈춤 | - | 31회 | 13회 · 349ms | 11회 · 134ms |
| JVM 확보 메모리(NMT) 최대 | - | - | - | 880MB (힙 512 + 비힙 356) |

**결정**: 힙 512MB, 컨테이너 1280m.
- 살아 있는 힙 최대 223MB + 6시간 다시 읽기 때 옛 캐시 31MB + 1024차원 모델 10MB ≈ 265MB > 512MB 의 절반 남짓 (384MB 면 70%라 전체 GC 가 잦고 멈춤이 2.6배).
- 컨테이너: 같은 부하 NMT 최대 880MB + 이미지 디코드 네이티브 버퍼·musl 여유 약 400MB. 1g 이면 여유 144MB 뿐이라 올림.
- 전환 중 두 색이 함께 떠도 실제 사용은 각 600~880MB (상한은 천장일 뿐).

그 밖: Tomcat 스레드 최대 200 → 50, Hikari 쉴 때 연결 10 → 2 (운영 실측 쉬는 연결 10개). 무한 Map 캐시 없음.

## 5. 앱 (발견 사항만)

- 기사 이미지 `expo-image cachePolicy="disk"` — 메모리 캐시를 쓰지 않음. 주제 커버 27장 960×480 webp(832KB). 손댈 것 없음.
- 무한 목록 `useInfiniteQuery` 에 `maxPages` 없음: 오래 내리면 쪽이 계속 쌓임 → #142(FlashList·쿼리 캐시)에서 다룸.
- 앱 진단 로그 링버퍼는 의견 보내기 작업에서 상한과 함께 만듦.

## 6. 배포 주의

- Dockerfile ENTRYPOINT 가 `sh -c "exec java $JAVA_OPTS -jar app.jar"` 로 바뀜. 헬스체크·종료 신호는 그대로(java 가 PID 1).
- 새 색만 새 옵션으로 뜸. 메모리 상한 1280m 에서 기동 실패하면 헬스체크 타임아웃으로 구 색이 계속 서비스(블루그린 그대로).
- `--memory-swap` 은 커널이 스왑 계정을 지원하지 않으면 경고만 내고 무시됨.
- 배포 뒤 확인: `docker stats`, `/admin/logs` 에 blue·green 폴더, `X-Request-Id` 응답 헤더.

## 7. 하지 않는 것

- 외부 로그 수집기(ELK·Loki) 도입, JSON 콘솔 로그(docker logs 가독성 유지), 운영 서버 설정 직접 변경.
