package kr.suhsaechan.secbrief.web.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationService;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryWriter;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchLevel;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.application.notification.UrgentAlertDispatchService;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.member.repository.PushTicketRepository;
import kr.suhsaechan.secbrief.member.service.PushDeviceService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 같은 묶음 알림 중복 방지 (DB, #163): 같은 틱 같은 묶음은 1건만, 이미 알린 묶음의 다른 기사는 처리 표시만 (발송기는 가짜)
 */
@SpringBootTest
@ActiveProfiles("test")
class StoryAlertDeduplicationTest extends PostgresContainerTestSupport {

    private static final String PUSH_TOKEN = "ExponentPushToken[story-dedupe]";
    // 묶음을 직접 만드는 짝 (규칙 판정과 무관)
    private static final StoryMatch TEST_MATCH = new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.SAME_CVE, 1.0);

    @Autowired
    private UrgentAlertDispatchService urgentAlertDispatchService;
    @Autowired
    private PushDeviceService pushDeviceService;
    @Autowired
    private PushDeviceRepository pushDeviceRepository;
    @Autowired
    private PushTicketRepository pushTicketRepository;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private ArticleClassificationService articleClassificationService;
    @Autowired
    private ArticleStoryWriter articleStoryWriter;
    @MockitoBean
    private PushSender pushSender;

    @BeforeEach
    void clearTablesAndEnableSender() {
        pushTicketRepository.deleteAll();
        pushDeviceRepository.deleteAll();
        articleRepository.deleteAll();
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> pushMessages = invocation.getArgument(0);
            return pushMessages.stream()
                    .map(pushMessage -> PushSendOutcome.accepted(pushMessage.pushToken(), "ticket-" + pushMessage.pushToken()))
                    .toList();
        });
        pushDeviceService.register(new PushDeviceRegisterRequest(PUSH_TOKEN, PushPlatform.ANDROID,
                Set.of(AlertCategory.KEV, AlertCategory.CRITICAL_CVE), null, new InterestsRequest(Set.of(), Set.of(), Set.of()), null));
    }

    @Test
    void sendsOneArticlePerStoryInSameTick() {
        Article kevArticle = saveUrgentVulnerability(SourceCode.CISA_KEV, "CVE-2026-51001", true);
        Article criticalArticle = saveUrgentVulnerability(SourceCode.NVD, "CVE-2026-51002", false);
        articleStoryWriter.join(criticalArticle.getId(), kevArticle.getId(), TEST_MATCH, StoryJoinSource.AUTO, Instant.now());

        assertThat(urgentAlertDispatchService.dispatchPendingAlerts().articleCount()).isEqualTo(2);

        PushMessage pushMessage = captureSentMessages(1).getFirst();
        // 2건이 아니라 1건 알림 (기사 번호가 실림)
        assertThat(pushMessage.data()).containsKey("articleId");
        assertThat(articleRepository.findById(criticalArticle.getId()).orElseThrow().getUrgentNotifiedAt()).isNotNull();
    }

    @Test
    void skipsLaterArticleOfAlreadyNotifiedStory() {
        Article kevArticle = saveUrgentVulnerability(SourceCode.CISA_KEV, "CVE-2026-52001", true);
        urgentAlertDispatchService.dispatchPendingAlerts();
        Article laterArticle = saveUrgentVulnerability(SourceCode.NVD, "CVE-2026-52002", false);
        articleStoryWriter.join(laterArticle.getId(), kevArticle.getId(), TEST_MATCH, StoryJoinSource.AUTO, Instant.now());

        assertThat(urgentAlertDispatchService.dispatchPendingAlerts().acceptedCount()).isZero();

        captureSentMessages(1);
        assertThat(articleRepository.findById(laterArticle.getId()).orElseThrow().getUrgentNotifiedAt()).isNotNull();
    }

    private List<PushMessage> captureSentMessages(int expectedSendCount) {
        ArgumentCaptor<List<PushMessage>> sentMessages = ArgumentCaptor.captor();
        verify(pushSender, times(expectedSendCount)).send(sentMessages.capture());
        return sentMessages.getValue();
    }

    private Article saveUrgentVulnerability(String sourceCode, String cveId, boolean isKev) {
        Source source = sourceRepository.findByCode(sourceCode).orElseThrow();
        Instant collectedAt = Instant.now();
        Article article = Article.create(source, new ArticleDraft(ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS,
                cveId + ": Example flaw", "https://example.test/cve/" + cveId, source.getDisplayName(), collectedAt,
                false, cveId, isKev ? null : new BigDecimal("9.8"), isKev ? null : "3.1", isKev, true), collectedAt);
        article.applyAiAnalysis("VULNERABILITY", null, ArticleImportance.NOTABLE, null);
        articleClassificationService.classify(article);
        return articleRepository.save(article);
    }
}
