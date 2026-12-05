package kr.suhsaechan.secbrief.application.errorwatch;

/** 서버 오류 종류: ERROR 로그 1줄, 5xx 응답 1건 */
public enum ServerErrorKind {
    ERROR_LOG,
    HTTP_5XX
}
