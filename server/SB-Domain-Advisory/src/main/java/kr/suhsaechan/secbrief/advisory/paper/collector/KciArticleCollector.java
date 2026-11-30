package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * KCI 수집기: 학술지(sereId)마다 전체 건수 확인 > 마지막 쪽부터 거꾸로 최대 3쪽 > 등록일(RESI_DT) since 이후만
 * 응답 정렬 순서가 명세에 없어 최근 등록분이 뒤쪽에 있다고 보고 읽음, 키·학술지 ID 가 없으면 수집하지 않음
 */
@Component
@RequiredArgsConstructor
public class KciArticleCollector implements PaperCollector {

    // 학술지 하나에서 읽는 최대 쪽 수 (마지막 쪽부터)
    static final int MAXIMUM_PAGE_COUNT_PER_JOURNAL = 3;
    static final int RECORDS_PER_PAGE = 100;
    private static final Duration DEFAULT_LOOKBACK = Duration.ofDays(30);
    private static final String JOURNAL_ID_DELIMITER = ",";
    // 공공데이터포털 "인코딩 키"를 넣은 경우 (원래 키는 % 가 없는 Base64 라 다시 인코딩하지 않음)
    private static final String URL_ENCODED_MARK = "%";

    private final FeedHttpClient feedHttpClient;
    private final SystemConfigService systemConfigService;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.KCI_API;
    }

    @Override
    public Optional<String> findMissingSetting() {
        if (systemConfigService.getSecret(ConfigKey.KCI_API_KEY).isBlank()) {
            return Optional.of("KCI 키가 필요해요");
        }
        if (toJournalIds().isEmpty()) {
            return Optional.of("KCI 학술지 ID가 필요해요");
        }
        return Optional.empty();
    }

    @Override
    public PaperCollectOutcome collect(PaperCollectRequest request) {
        String encodedServiceKey = toEncodedServiceKey(systemConfigService.getSecret(ConfigKey.KCI_API_KEY).strip());
        Instant since = request.since() != null ? request.since() : request.now().minus(DEFAULT_LOOKBACK);
        List<CollectedPaper> papers = new ArrayList<>();
        for (String journalId : toJournalIds()) {
            papers.addAll(collectJournal(request.source().getFeedUrl(), encodedServiceKey, journalId, since));
        }
        return PaperCollectOutcome.ofPapers(papers);
    }

    // 학술지 1곳: 건수만 1건 요청 > 마지막 쪽부터 거꾸로
    private List<CollectedPaper> collectJournal(String feedUrl, String encodedServiceKey, String journalId, Instant since) {
        int totalCount = KciArticleParser.parse(feedHttpClient.fetch(toPageUrl(feedUrl, encodedServiceKey, journalId, 1, 1)))
                .totalCount();
        int lastPageNumber = (totalCount + RECORDS_PER_PAGE - 1) / RECORDS_PER_PAGE;
        int firstPageNumber = Math.max(1, lastPageNumber - MAXIMUM_PAGE_COUNT_PER_JOURNAL + 1);
        List<CollectedPaper> papers = new ArrayList<>();
        for (int pageNumber = lastPageNumber; pageNumber >= firstPageNumber; pageNumber--) {
            byte[] responseBody = feedHttpClient.fetch(
                    toPageUrl(feedUrl, encodedServiceKey, journalId, pageNumber, RECORDS_PER_PAGE));
            KciArticleParser.parse(responseBody).papers().stream()
                    .filter(paper -> paper.publishedAt() != null && !paper.publishedAt().isBefore(since))
                    .forEach(papers::add);
        }
        return papers;
    }

    static String toPageUrl(String feedUrl, String encodedServiceKey, String journalId, int pageNumber, int recordCount) {
        return feedUrl + "?ServiceKey=" + encodedServiceKey
                + "&pageNo=" + pageNumber
                + "&recordCnt=" + recordCount
                + "&sereId=" + URLEncoder.encode(journalId, StandardCharsets.UTF_8);
    }

    static String toEncodedServiceKey(String serviceKey) {
        return serviceKey.contains(URL_ENCODED_MARK) ? serviceKey : URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
    }

    // 쉼표 구분 학술지 ID (빈 칸 버림)
    private List<String> toJournalIds() {
        return Arrays.stream(systemConfigService.getString(ConfigKey.KCI_JOURNAL_IDS).split(JOURNAL_ID_DELIMITER))
                .map(String::strip)
                .filter(journalId -> !journalId.isEmpty())
                .toList();
    }
}
