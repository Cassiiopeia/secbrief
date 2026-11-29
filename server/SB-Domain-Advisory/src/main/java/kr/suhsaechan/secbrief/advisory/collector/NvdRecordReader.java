package kr.suhsaechan.secbrief.advisory.collector;

import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/**
 * NVD 기간 읽기 (변경 추적): 게시일 또는 마지막 수정일 범위 > 페이지 2000건씩 끝까지 > 페이지마다 넘겨 줌
 * 요청 간격은 수집기와 같은 NvdRequestThrottle, 범위는 NVD 상한 120일 안이어야 함
 */
@Component
public class NvdRecordReader {

    // NVD 날짜 범위 질의 최대 길이 (넘으면 NVD 가 404)
    public static final Duration MAXIMUM_WINDOW = Duration.ofDays(120);
    // 수집기와 같은 형식 (오프셋 없음 = UTC)
    private static final DateTimeFormatter NVD_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS").withZone(ZoneOffset.UTC);

    private final FeedHttpClient feedHttpClient;
    private final NvdRequestThrottle requestThrottle;

    public NvdRecordReader(FeedHttpClient feedHttpClient, NvdRequestThrottle requestThrottle) {
        this.feedHttpClient = feedHttpClient;
        this.requestThrottle = requestThrottle;
    }

    /**
     * 범위 [start, end] 의 CVE 를 페이지마다 pageConsumer 로 (반환: 읽은 CVE 수)
     * 요청·파싱 실패는 그대로 던짐 (호출부가 실패 기록, 다음 틱에 같은 범위부터)
     */
    public int readRecords(String feedUrl, NvdDateWindowKind windowKind, Instant start, Instant end,
                           Consumer<List<NvdCveRecord>> pageConsumer) {
        int readCount = 0;
        int startIndex = 0;
        NvdRecordPage page;
        do {
            requestThrottle.awaitTurn();
            byte[] responseBytes = feedHttpClient.fetch(toRequestUrl(feedUrl, windowKind, start, end, startIndex));
            page = NvdResponseParser.parseRecords(new ByteArrayInputStream(responseBytes));
            pageConsumer.accept(page.records());
            readCount += page.records().size();
            startIndex = page.startIndex() + page.resultsPerPage();
        } while (page.hasNextPage());
        return readCount;
    }

    /**
     * 요청 주소: {feedUrl}?{시작 이름}=..&{끝 이름}=..&resultsPerPage=2000&startIndex=n
     */
    String toRequestUrl(String feedUrl, NvdDateWindowKind windowKind, Instant start, Instant end, int startIndex) {
        return new StringBuilder(feedUrl)
                .append('?').append(windowKind.startParameterName()).append('=').append(NVD_DATE_FORMATTER.format(start))
                .append('&').append(windowKind.endParameterName()).append('=').append(NVD_DATE_FORMATTER.format(end))
                .append("&resultsPerPage=").append(NvdArticleCollector.RESULTS_PER_PAGE)
                .append("&startIndex=").append(startIndex)
                .toString();
    }
}
