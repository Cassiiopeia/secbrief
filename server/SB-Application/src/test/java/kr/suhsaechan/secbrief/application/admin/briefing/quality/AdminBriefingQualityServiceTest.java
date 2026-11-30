package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import static kr.suhsaechan.secbrief.advisory.support.SourceFixtures.createSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.summary.quality.BriefQualityBatchService;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import org.junit.jupiter.api.Test;

/**
 * 사실 값만 대조하는 출처 이름: 켜진 출처를 다시 받기 방식으로 나눔 (다시 받지 않음, 게시자 요약만), 그 외 방식은 뺌 (#192)
 */
class AdminBriefingQualityServiceTest {

    private final SourceRepository sourceRepository = mock(SourceRepository.class);
    private final AdminBriefingQualityService service = new AdminBriefingQualityService(
            mock(AdminBriefingQualityQueryRepository.class), mock(BriefQualityBatchService.class),
            mock(SystemConfigService.class), sourceRepository, Clock.systemUTC());

    @Test
    void groupsEnabledSourceNamesByRefetchMethod() {
        when(sourceRepository.findAllByIsEnabledTrueOrderByIdAsc()).thenReturn(List.of(
                news(SourceCode.THE_HACKER_NEWS), news(SourceCode.DAILYSECU), news(SourceCode.BOANNEWS),
                news(SourceCode.KREBS_ON_SECURITY), news(SourceCode.BLEEPING_COMPUTER)));

        AdminBriefingQualityFactsOnlySources factsOnlySources = service.loadFactsOnlySources();

        assertThat(factsOnlySources.notRefetchedSourceNames())
                .containsExactly("표시명 THE_HACKER_NEWS", "표시명 KREBS_ON_SECURITY");
        assertThat(factsOnlySources.publisherSummarySourceNames())
                .containsExactly("표시명 DAILYSECU", "표시명 BOANNEWS");
    }

    private static Source news(String sourceCode) {
        return createSource(sourceCode, ArticleKind.NEWS, ArticleRegion.OVERSEAS, FeedFormat.RSS, null);
    }
}
