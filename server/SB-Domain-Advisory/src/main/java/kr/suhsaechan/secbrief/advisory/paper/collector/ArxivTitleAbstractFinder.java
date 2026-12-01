package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.collector.RequestIntervalThrottle;
import kr.suhsaechan.secbrief.advisory.paper.LatexAccentDecoder;
import kr.suhsaechan.secbrief.advisory.paper.PaperTitleKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * arXiv API 제목 검색으로 초록 찾기 (#221, 학회 페이지에 초록이 없는 IEEE S&P·ACM CCS 보조)
 * 제목 구 검색 5건 > 제목 정규화 키(PaperTitleKey)가 완전히 같은 entry 의 초록만, 비슷한 제목은 쓰지 않음
 * arXiv 메타데이터(초록 포함)는 CC0, API 이용 조건 3초에 1회 > 요청 사이 간격 유지
 */
@Slf4j
@Component
public class ArxivTitleAbstractFinder {

    static final String API_QUERY_URL = "https://export.arxiv.org/api/query";
    // 같은 제목 후보 수 (판·교차 등재 대비)
    static final int MAXIMUM_RESULT_COUNT = 5;
    // 검색어 낱말: 글자·숫자 덩어리 (문장부호는 arXiv 검색 문법과 겹쳐 뺌)
    private static final Pattern NON_WORD_RUN = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final FeedHttpClient feedHttpClient;
    private final RequestIntervalThrottle requestThrottle;

    @Autowired
    public ArxivTitleAbstractFinder(FeedHttpClient feedHttpClient, Clock clock,
            @Value("${secbrief.paper.arxiv-api-request-interval-milliseconds}") long requestIntervalMilliseconds) {
        this(feedHttpClient, new RequestIntervalThrottle(Duration.ofMillis(requestIntervalMilliseconds), clock, Thread::sleep));
    }

    // 대기 기록용 간격 조절기를 넣는 테스트용
    ArxivTitleAbstractFinder(FeedHttpClient feedHttpClient, RequestIntervalThrottle requestThrottle) {
        this.feedHttpClient = feedHttpClient;
        this.requestThrottle = requestThrottle;
    }

    /** 제목이 정규화 후 완전히 같은 arXiv 논문의 초록 (없으면 empty, 요청 실패는 CustomException) */
    public Optional<String> findAbstractTextByExactTitle(String title) {
        String query = toTitlePhraseQuery(title);
        if (query == null) {
            return Optional.empty();
        }
        requestThrottle.awaitTurn();
        byte[] atomBody = feedHttpClient.fetch(toQueryUrl(query));
        String titleKey = PaperTitleKey.of(LatexAccentDecoder.toUnicodeText(title));
        Optional<ArxivApiParser.ArxivApiEntry> sameTitleEntry = ArxivApiParser.parse(atomBody).stream()
                .filter(entry -> PaperTitleKey.of(LatexAccentDecoder.toUnicodeText(entry.title())).equals(titleKey))
                .findFirst();
        sameTitleEntry.ifPresent(entry -> log.debug("[paper abstract] arxiv title matched : url={}", entry.abstractPageUrl()));
        return sameTitleEntry.map(ArxivApiParser.ArxivApiEntry::abstractText);
    }

    /** 제목 > 제목 구 검색어 ti:"낱말 낱말 ..." (낱말이 없으면 null) */
    static String toTitlePhraseQuery(String title) {
        if (title == null) {
            return null;
        }
        String words = Arrays.stream(NON_WORD_RUN.split(LatexAccentDecoder.toUnicodeText(title)))
                .filter(word -> !word.isEmpty())
                .collect(Collectors.joining(" "));
        return words.isEmpty() ? null : "ti:\"" + words + "\"";
    }

    static String toQueryUrl(String query) {
        return API_QUERY_URL + "?search_query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&start=0&max_results=" + MAXIMUM_RESULT_COUNT;
    }
}
