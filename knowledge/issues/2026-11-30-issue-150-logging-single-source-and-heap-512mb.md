---
type: issue-knowledge
id: "issue-150"
title: "서버 로그 단일 원본(logback-spring.xml)·요청 id·민감값 가림·관리자 로그 화면과 JVM 힙 512MB·컨테이너 1280m 근거"
created: 2026-11-30
topics: ["logging", "memory", "jvm", "admin-logs", "request-id"]
status: active
related: ["[[issue-172]]", "[[issue-149]]", "[[issue-10]]", "[[issue-40]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/150"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:43+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.11.0"
build_number: 24
issue: 150
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/150"
feature: "spring"
commit_base: "6c21bee91ce102d71159dd2d57818d90b0dfb93b"
commit_head: "4943dbe3e5bbdbdda53d6161233c7aedf077a589"
commit_count: 3
merge_commit: "577528347220b15a14bbc7d68d59e6e9ad239d15"
changed_modules: ["server/SB-Application", "server/SB-Web", "server/SB-Common", ".github", "docs", "server"]
main_files: ["server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/admin/log/AdminLogQueryService.java", "server/SB-Web/src/main/resources/templates/admin/logs.html", "server/SB-Application/src/main/java/kr/suhsaechan/secbrief/application/admin/log/LogFileReader.java", "server/SB-Common/src/main/java/kr/suhsaechan/secbrief/common/logging/RepeatedLogSuppressionFilter.java", "server/SB-Application/src/test/java/kr/suhsaechan/secbrief/application/admin/log/AdminLogQueryServiceTest.java", "server/SB-Web/src/main/java/kr/suhsaechan/secbrief/web/admin/support/AdminLogFilter.java", "server/SB-Web/src/main/java/kr/suhsaechan/secbrief/web/admin/controller/AdminLogController.java", "docs/superpowers/specs/2026-11-29-logging-and-memory-design.md"]
lines_added: 2410
lines_deleted: 52
config_keys: ["application.yml:spring.datasource.hikari.maximum-pool-size", "application.yml:spring.datasource.hikari.minimum-idle", "application.yml:server.tomcat.threads.max", "application.yml:secbrief.logging.directory", "application.yml:secbrief.logging.instance"]
env_or_secret_names: ["CONTAINER_MEMORY_LIMIT", "SECBRIEF_LOG_DIRECTORY", "SECBRIEF_INSTANCE"]
---

# 서버 로그 단일 원본(logback-spring.xml)·요청 id·민감값 가림·관리자 로그 화면과 JVM 힙 512MB·컨테이너 1280m 근거

로그 설정은 `logback-spring.xml` 한 곳, 가림은 `SensitiveLogMasker` 한 곳. 운영 힙 512MB·컨테이너 1280m 은 최대 부하 실측 근거로 정한 값.

## 배경
- 운영 실측(blue 42시간): 컨테이너 메모리 상한 없음, JVM 힙 상한 4.4GB(호스트 25% 기본값), G1, 파일 로그 없음(콘솔만)
- 로그 59%가 수집 `new=0, merged=0` 줄. 민감값 노출은 0건이었으나 공통 가림 지점 없음

## 결정
- 로그 설정 단일 원본 `logback-spring.xml`, 값은 `application.yml secbrief.logging.*`
- 콘솔은 사람이 읽는 줄 유지(docker logs 가독성), 파일만 JSON 한 줄. 버린 대안: JSON 콘솔 로그, 외부 수집기(ELK·Loki) 도입 (설계 §7 하지 않는 것)
- 파일 폴더를 인스턴스(blue/green)마다 분리, 호스트 볼륨이라 서로의 로그 읽기 가능
- 요청 id 필터는 #149 `RequestIdFilter` 하나로 합침. 형식 검사 `RequestIdFormat`, MDC 키 `LogMdcKeys` 한 곳
- 가림은 쓸 때 + 관리자 조회·내려받기 때 한 번 더 (예전 형식 날것 줄 대비)
- 힙 384MB > 512MB: 살아 있는 힙 최대 223MB + 6시간 캐시 다시 읽기 31MB + 1024차원 모델 10MB ≈ 265MB. 384MB면 70%라 전체 GC 잦고 멈춤 2.6배
- 컨테이너 1g > 1280m: 같은 부하 NMT 최대 880MB, 1g면 여유 144MB뿐
- Tomcat 스레드 200 > 50, Hikari 쉴 때 연결 10 > 2, SerialGC

## 동작 변화
- 모든 로그 줄에 `requestId`·인스턴스. `X-Request-Id`가 형식에 맞으면 그 값, 아니면 새 UUID를 응답 헤더로 반환
- 같은 로거·메시지 틀 WARN 이상은 60초에 5건 + 요약 1줄(`[log suppress] repeated`)
- 파일 로그 20MB·날짜마다 `.log.gz`, 30일·인스턴스당 300MB 상한, 비동기 쓰기
- 관리자 `/admin/logs`: 로그 보기·오류 묶음 탭, `.log`/`.gz` 내려받기(관리자 기록), 대시보드 24시간 ERROR 수
- 수집 "새 글 없음"·"변경 없음" 줄 DEBUG로 (하루 로그 약 60% 감소)
- 실측 전후(로컬, NAS 기본값 재현): NMT 822MB > 537MB, 스레드 82 > 48, 처리량 차이 없음 범위

## 코드 위치
- `server/SB-Web/src/main/resources/logback-spring.xml`
- `server/SB-Common/.../common/logging/SensitiveLogMasker.java > SensitiveLogMasker`
- `server/SB-Common/.../common/logging/RepeatedLogSuppressionFilter.java > RepeatedLogSuppressionFilter`
- `server/SB-Web/.../web/filter/RequestIdFilter.java > RequestIdFilter`
- `server/SB-Application/.../application/admin/log/AdminLogQueryService.java > AdminLogQueryService`
- `server/SB-Application/.../application/admin/log/LogFileReader.java > LogFileReader`
- `server/SB-Web/.../web/admin/controller/AdminLogController.java > AdminLogController`
- `server/Dockerfile > JAVA_OPTS`, 배포 워크플로 `PROJECT-SPRING-SYNOLOGY-SECBRIEF-CICD.yaml > CONTAINER_MEMORY_LIMIT`

## 주의점
- 힙(`Dockerfile JAVA_OPTS`)과 컨테이너 상한(`CONTAINER_MEMORY_LIMIT`)은 함께 바꿔야 함
- `-XX:+ExitOnOutOfMemoryError`: OOM이면 컨테이너 즉시 종료. 임베딩 캐시 상한(1만 건·180일)이나 이미지 줄이기 동시 상한(#172)을 풀면 힙 계산 다시
- `logback-spring.xml` fileNamePattern과 `LogFileReader` 파일 이름 패턴이 맞물림. 한쪽만 바꾸면 관리자 화면이 넘긴 파일을 못 읽음
- 비동기 파일 쓰기는 대기열 80% 차면 INFO 이하부터 버림 (폭주 시 파일에 INFO 누락, 콘솔에는 남음)
- 관리자 조회 상한: 기간 7일, 읽는 줄 200만, 내려받기 20만 건, 오류 묶음 300개. 같은 밀리초 쪽 경계 줄은 "이전 기록 더 보기"에서 빠질 수 있음
- 요청 id로 찾을 수 있는 건 실패(4xx·5xx)·3초 넘는 요청과 그 안의 경고·오류 로그뿐 (성공 요청은 줄 안 남김)

## 검증
- 서버 전체 테스트 1,442건 통과
- 최대 부하(임베딩 9,924건 + 4799px 공지 동시 4×5장 + 검색 동시 20): 512MB에서 20장 모두 저장, 전체 GC 11회·최장 134ms
- v0.12.0 운영 배포(2026-11-30) 후 health UP

## 후속
- 앱 무한 목록 `useInfiniteQuery` `maxPages` 없음 > #142에서 다룸
- 작업 중 발견: #172(이미지 줄이기 OOM), #159(로거 칸 표 넘침) 같은 브랜치에서 수정

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/150
- https://github.com/Cassiiopeia/secbrief/pull/174
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/150#issuecomment-7273986567
- 설계: `docs/superpowers/specs/2026-11-29-logging-and-memory-design.md`
