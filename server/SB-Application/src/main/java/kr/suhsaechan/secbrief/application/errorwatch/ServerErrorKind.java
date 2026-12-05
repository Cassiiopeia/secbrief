package kr.suhsaechan.secbrief.application.errorwatch;

/** 서버 오류 종류: ERROR 로그 1줄, 5xx 응답 1건, 주기 작업 실패 1번 (#293, 저장 열 16자) */
public enum ServerErrorKind {
    ERROR_LOG,
    HTTP_5XX,
    SCHEDULED_TASK
}
