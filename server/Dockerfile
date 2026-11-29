# secbrief Spring Boot 서버 이미지 (빌드: ./gradlew :SB-Web:bootJar)
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

ENV TZ=Asia/Seoul
RUN apk add --no-cache tzdata && \
    cp /usr/share/zoneinfo/$TZ /etc/localtime && \
    echo $TZ > /etc/timezone

COPY SB-Web/build/libs/app.jar app.jar

HEALTHCHECK --interval=60s --timeout=10s --start-period=60s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8080/api/health || exit 1

EXPOSE 8080

# 파일 로그 폴더: 호스트 볼륨 /mnt 아래 (application.yml secbrief.logging.directory, 인스턴스 폴더는 SECBRIEF_INSTANCE)
ENV SECBRIEF_LOG_DIRECTORY=/mnt/logs/app

# JVM 메모리 상한 (#150 실측: 운영 RSS 612MB·최고 826MB, 힙 상한이 호스트 17GB의 25%=4.4GB 로 열려 있었음)
# 힙 512MB: 최대 부하(임베딩 캐시 1만 건 적재 + 4799px 공지 이미지 동시 4장 + 검색 동시 20)에서 살아 있는 힙 최대 223MB,
#   6시간 전체 다시 읽기(옛 캐시 30MB 동시 보유)·1024차원 모델까지 더해도 절반 안팎. SerialGC(G1 부가 메모리 60MB > 1MB), 스레드 스택 512KB
# 컨테이너 메모리 상한은 배포 워크플로 CONTAINER_MEMORY_LIMIT (같은 부하 JVM 확보 메모리 최대 880MB + 여유). 바꿀 때 함께 확인
ENV JAVA_OPTS="-Xms64m -Xmx512m -XX:MaxMetaspaceSize=256m -XX:ReservedCodeCacheSize=128m -XX:MaxDirectMemorySize=64m -Xss512k -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"

# sh -c + exec: JAVA_OPTS 를 펼치고 java 가 PID 1 로 종료 신호를 받음
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
