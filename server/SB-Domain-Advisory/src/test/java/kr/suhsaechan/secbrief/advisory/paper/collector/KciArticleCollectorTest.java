package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.createPaperSource;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.createRequest;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import org.junit.jupiter.api.Test;

/**
 * KCI 수집기: 설정 빠짐 안내, 건수 확인 > 마지막 쪽부터 거꾸로 3쪽, 등록일 거름, 키 인코딩
 */
class KciArticleCollectorTest {

    private static final Instant NOW = Instant.parse("2026-11-30T03:00:00Z");
    private static final String FEED_URL = "https://apis.data.go.kr/B552540/KCIOpenApi/artiInfo/openApiM310List";

    private final FeedHttpClient feedHttpClient = mock(FeedHttpClient.class);
    private final SystemConfigService systemConfigService = mock(SystemConfigService.class);
    private final KciArticleCollector collector = new KciArticleCollector(feedHttpClient, systemConfigService);
    private final Source source = createPaperSource(FeedFormat.KCI_API, FEED_URL);

    @Test
    void reportsMissingKeyThenMissingJournalIds() {
        when(systemConfigService.getSecret(ConfigKey.KCI_API_KEY)).thenReturn("");
        when(systemConfigService.getString(ConfigKey.KCI_JOURNAL_IDS)).thenReturn("");
        assertThat(collector.findMissingSetting()).contains("KCI 키가 필요해요");

        when(systemConfigService.getSecret(ConfigKey.KCI_API_KEY)).thenReturn("invented-key");
        assertThat(collector.findMissingSetting()).contains("KCI 학술지 ID가 필요해요");

        when(systemConfigService.getString(ConfigKey.KCI_JOURNAL_IDS)).thenReturn(" SER000000001 , ");
        assertThat(collector.findMissingSetting()).isEmpty();
    }

    @Test
    void readsLastPagesBackwardsAndKeepsRecentRegistrations() {
        when(systemConfigService.getSecret(ConfigKey.KCI_API_KEY)).thenReturn("a+b/c==");
        when(systemConfigService.getString(ConfigKey.KCI_JOURNAL_IDS)).thenReturn("SER000000001");
        // 고정 응답 totalCount 250 > 마지막 쪽 3, 3·2·1 쪽
        when(feedHttpClient.fetch(anyString())).thenReturn(readFixture("kci-articles.xml"));

        var papers = collector.collect(createRequest(source, Instant.parse("2026-11-01T00:00:00Z"), NOW, Set.of())).papers();

        assertThat(papers).extracting(CollectedPaper::externalId).containsOnly("ART009990001").hasSize(3);
        String keyPrefix = FEED_URL + "?ServiceKey=a%2Bb%2Fc%3D%3D";
        verify(feedHttpClient).fetch(keyPrefix + "&pageNo=1&recordCnt=1&sereId=SER000000001");
        verify(feedHttpClient).fetch(keyPrefix + "&pageNo=3&recordCnt=100&sereId=SER000000001");
        verify(feedHttpClient).fetch(keyPrefix + "&pageNo=2&recordCnt=100&sereId=SER000000001");
        verify(feedHttpClient).fetch(keyPrefix + "&pageNo=1&recordCnt=100&sereId=SER000000001");
        verify(feedHttpClient, times(4)).fetch(anyString());
    }

    @Test
    void keepsAlreadyEncodedKey() {
        assertThat(KciArticleCollector.toEncodedServiceKey("a%2Bb%3D")).isEqualTo("a%2Bb%3D");
        assertThat(KciArticleCollector.toEncodedServiceKey("a+b=")).isEqualTo("a%2Bb%3D");
    }
}
