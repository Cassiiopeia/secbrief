package kr.suhsaechan.secbrief.application.errorwatch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 오류 종류 이름: 예외 + 발생 위치, 위치 없는 예외, 예외 없는 로그
 */
class ServerErrorLogSummaryTest {

    @Test
    void groupsByExceptionAndLocation() {
        String first = ServerErrorLogSummary.ofThrowable("IllegalStateException", "FooService:42", "save failed : id={}");
        String second = ServerErrorLogSummary.ofThrowable("IllegalStateException", "FooService:42", "load failed");

        assertThat(ServerErrorLogSummary.toGroupName("FooService", first)).isEqualTo("IllegalStateException @FooService:42")
                .isEqualTo(ServerErrorLogSummary.toGroupName("OtherLogger", second));
    }

    @Test
    void addsLoggerWhenLocationIsMissing() {
        String summary = ServerErrorLogSummary.ofThrowable("SocketTimeoutException", null, "call failed");

        assertThat(ServerErrorLogSummary.toGroupName("HikariPool", summary)).isEqualTo("SocketTimeoutException (HikariPool)");
    }

    @Test
    void keepsTemplateWhenThereIsNoException() {
        assertThat(ServerErrorLogSummary.toGroupName("FooService", "[foo] failed 500 : a | b={}"))
                .isEqualTo("FooService: [foo] failed 500 : a | b={}");
        assertThat(ServerErrorLogSummary.toGroupName("FooService", "failed | cause={}"))
                .isEqualTo("FooService: failed | cause={}");
    }
}
