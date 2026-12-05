package kr.suhsaechan.secbrief.application.errorwatch;

import java.time.Instant;

/**
 * 오류 묶음 1칸: 10분 구간 + 종류 + 나온 곳(로거 이름·경로 틀) + 내용(메시지 틀·상태 코드)
 * 인자 값·예외 문구는 담지 않음 (개인정보·비밀값 차단)
 */
public record ServerErrorKey(Instant bucketStartedAt, ServerErrorKind kind, String origin, String summary) {
}
