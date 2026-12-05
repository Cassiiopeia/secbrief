-- 서버 오류 감시 (#267): ERROR 로그·5xx 응답을 10분 구간 건수로만 저장 (14일 보관)
-- 배포 전환 중 이전 서버: 새 표를 읽지 않음

create table server_error_bucket (
    bucket_started_at timestamptz  not null,
    -- ServerErrorKind: ERROR_LOG, HTTP_5XX
    kind              varchar(16)  not null,
    -- 로거 이름 또는 경로 틀
    origin            varchar(150) not null,
    -- 메시지 틀(+ 예외 종류·코드 위치) 또는 메서드 + 상태 코드. 인자 값은 담지 않음
    summary           varchar(300) not null,
    error_count       bigint       not null,
    primary key (bucket_started_at, kind, origin, summary)
);
