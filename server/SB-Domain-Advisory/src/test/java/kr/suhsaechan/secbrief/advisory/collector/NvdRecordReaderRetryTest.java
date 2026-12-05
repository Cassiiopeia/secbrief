package kr.suhsaechan.secbrief.advisory.collector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * NVD 페이지 읽기 재시도: 10초, 20초, 40초 대기 후 다시, 4번째 실패는 던짐
 */
class NvdRecordReaderRetryTest {

    private static final Instant START = Instant.parse("2026-11-01T00:00:00Z");
    private static final byte[] EMPTY_PAGE =
            "{\"resultsPerPage\":0,\"startIndex\":0,\"totalResults\":0,\"vulnerabilities\":[]}".getBytes(UTF_8);

    private final FeedHttpClient feedHttpClient = mock(FeedHttpClient.class);
    private final List<Duration> sleptDurations = new ArrayList<>();
    // 시각이 멈춘 시계: 요청 간격 대기도 매번 6초로 기록되므로 재시도 대기만 골라 확인
    private final NvdRecordReader reader = new NvdRecordReader(feedHttpClient,
            new NvdRequestThrottle(Clock.fixed(START, ZoneOffset.UTC), sleptDurations::add));

    @Test
    void retriesFailedPageWithGrowingDelays() {
        CustomException failure = new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=503");
        when(feedHttpClient.fetch(anyString())).thenThrow(failure, failure, failure).thenReturn(EMPTY_PAGE);

        read();

        verify(feedHttpClient, times(4)).fetch(anyString());
        assertThat(toRetryDelays()).containsExactlyElementsOf(NvdRecordReader.PAGE_RETRY_DELAYS);
    }

    @Test
    void throwsAfterLastRetry() {
        when(feedHttpClient.fetch(anyString())).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=429"));

        assertThatThrownBy(this::read).isInstanceOf(CustomException.class);
        verify(feedHttpClient, times(4)).fetch(anyString());
    }

    private void read() {
        reader.readRecords("https://nvd.test/cves", NvdDateWindowKind.PUBLISHED, START, START.plusSeconds(60), records -> { });
    }

    private List<Duration> toRetryDelays() {
        return sleptDurations.stream()
                .filter(duration -> duration.compareTo(NvdRequestThrottle.MINIMUM_REQUEST_INTERVAL) > 0)
                .filter(NvdRecordReader.PAGE_RETRY_DELAYS::contains)
                .toList();
    }
}
