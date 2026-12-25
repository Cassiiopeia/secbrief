package kr.suhsaechan.secbrief.application.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;
import org.mockito.ArgumentCaptor;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleClassificationState;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSourceChangeState;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.notification.AccountAlertSettingsLookup;
import kr.suhsaechan.secbrief.application.notification.AlertCandidate;
import kr.suhsaechan.secbrief.application.notification.AlertRoute;
import kr.suhsaechan.secbrief.application.notification.AlertRoutingPolicy;
import kr.suhsaechan.secbrief.application.notification.DeviceAlertSettings;
import kr.suhsaechan.secbrief.application.notification.DigestBroadening;
import kr.suhsaechan.secbrief.application.notification.MorningDigestRecorder;
import kr.suhsaechan.secbrief.application.notification.MorningDigestService;
import kr.suhsaechan.secbrief.application.notification.ProductDigestFallback;
import kr.suhsaechan.secbrief.application.notification.PushDeliveryRecorder;
import kr.suhsaechan.secbrief.application.notification.QueuedAlertRelevance;
import kr.suhsaechan.secbrief.application.story.StoryAlertDeduplicator;
import kr.suhsaechan.secbrief.application.story.StoryAlertDuplicates;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.DigestItem;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.DigestItemRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 로그인 합치기 규칙 (설계 §4 표 줄마다): 관심 기술 합집합, 받는 방식(새 계정 기기 값·쓰던 계정 계정 값), 저장 합집합(이른 시각·300),
 * 읽음 합집합(기기 먼저·500)
 * 아침 요약 넓히기 규칙 (#410, 새 테스트 파일 없이 여기에): 하루 1번, 방해 금지, 같은 글 두 번 없음, 끄면 예전 동작
 */
class DeviceStateMergePolicyTest {

    private static final Instant T1 = Instant.parse("2026-11-30T01:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T01:00:00Z");
    private static final DeliverySettings DEVICE_IMMEDIATE = new DeliverySettings(AlertDeliveryMode.IMMEDIATE, LocalTime.of(7, 30));
    private static final DeliverySettings ACCOUNT_DIGEST = new DeliverySettings(AlertDeliveryMode.DIGEST, LocalTime.of(9, 0));

    @Test
    void existingAccountUnionsInterestsAndKeepsAccountDelivery() {
        RetentionDataState account = new RetentionDataState(new AlertInterests(Set.of("chrome"), Set.of(), Set.of("npm")),
                ACCOUNT_DIGEST, List.of(), List.of());
        RetentionDataState device = new RetentionDataState(new AlertInterests(Set.of("fortios"), Set.of("network"), Set.of("npm")),
                DEVICE_IMMEDIATE, List.of(), List.of());

        RetentionDataState merged = DeviceStateMergePolicy.merge(false, account, device);

        assertThat(merged.interests().productCodes()).containsExactlyInAnyOrder("chrome", "fortios");
        assertThat(merged.interests().fieldCodes()).containsExactly("network");
        assertThat(merged.interests().ecosystemCodes()).containsExactly("npm");
        assertThat(merged.deliverySettings()).isEqualTo(ACCOUNT_DIGEST);
    }

    @Test
    void savedArticlesKeepEarliestTimeAndNewestThreeHundred() {
        List<SavedArticleEntry> accountSaved = new ArrayList<>(List.of(new SavedArticleEntry(12, T2), new SavedArticleEntry(15, T2)));
        List<SavedArticleEntry> deviceSaved = List.of(new SavedArticleEntry(12, T1), new SavedArticleEntry(20, T1));

        List<SavedArticleEntry> merged = DeviceStateMergePolicy.mergeSavedArticles(accountSaved, deviceSaved);

        // 같은 기사는 이른 시각, 최근 저장 먼저
        assertThat(merged).containsExactly(new SavedArticleEntry(15, T2), new SavedArticleEntry(20, T1),
                new SavedArticleEntry(12, T1));

        // 301개 > 가장 오래된 1개 버림
        List<SavedArticleEntry> manySaved = LongStream.rangeClosed(1, 301)
                .mapToObj(articleId -> new SavedArticleEntry(articleId, T1.plusSeconds(articleId))).toList();
        List<SavedArticleEntry> trimmed = DeviceStateMergePolicy.mergeSavedArticles(manySaved, List.of());
        assertThat(trimmed).hasSize(300);
        assertThat(trimmed).extracting(SavedArticleEntry::articleId).doesNotContain(1L);
    }

    // ---- 아침 요약 넓히기 (#410) ----

    // 2026-12-25 08:00 서울 (요약 시각)
    private static final Instant DIGEST_NOW = Instant.parse("2026-12-24T23:00:00Z");
    private static final long DEVICE_ID = 1L;
    private static final long ARTICLE_ID = 100L;

    @Test
    void productFallbackDigestIsSentOnlyOncePerDay() {
        DigestFixture fixture = new DigestFixture(true, productDevice(AlertDeliveryMode.DIGEST));

        assertThat(fixture.sendAt(DIGEST_NOW)).isEqualTo(1);
        assertThat(fixture.sendAt(DIGEST_NOW.plusSeconds(600))).isZero();
    }

    @Test
    void productFallbackDigestWaitsDuringQuietHours() {
        PushDevice device = productDevice(AlertDeliveryMode.DIGEST);
        device.updateQuietHours(new QuietHours(true, LocalTime.of(7, 0), LocalTime.of(9, 0), "Asia/Seoul"));

        assertThat(new DigestFixture(true, device).sendAt(DIGEST_NOW)).isZero();
    }

    @Test
    void productFallbackNeverRepeatsAnArticleAlreadyAlerted() {
        // 공통 기록(기기 번호 없음)과 그 기기 전용 기록 둘 다
        for (Long sentDeviceId : new Long[] {null, DEVICE_ID}) {
            DigestFixture fixture = new DigestFixture(true, productDevice(AlertDeliveryMode.DIGEST));
            List<Object[]> sentRows = new ArrayList<>();
            sentRows.add(new Object[] {sentDeviceId, ARTICLE_ID});
            when(fixture.notificationRepository.findSentArticleRows(anyCollection(), anyCollection())).thenReturn(sentRows);

            assertThat(fixture.sendAt(DIGEST_NOW)).isZero();
        }
    }

    @Test
    void switchOffKeepsPreviousBehaviour() {
        DigestFixture fixture = new DigestFixture(false, productDevice(AlertDeliveryMode.DIGEST));
        assertThat(fixture.sendAt(DIGEST_NOW)).isZero();
        verify(fixture.pushDeviceRepository, never()).findAllWithAlertSettings();

        // 바로 알림 받는 기기는 켜도 대신 글 없음
        assertThat(new DigestFixture(true, productDevice(AlertDeliveryMode.IMMEDIATE)).sendAt(DIGEST_NOW)).isZero();

        // 분야 관심의 주요 아닌 글: 켜면 요약, 끄면 안 알림, 바로 알림 받는 기기는 늘지 않음
        AlertCandidate candidate = new AlertCandidate(mock(Article.class), null, false, false, null, "browser", null, false);
        assertThat(route(candidate, AlertDeliveryMode.DIGEST, true)).isEqualTo(AlertRoute.DIGEST);
        assertThat(route(candidate, AlertDeliveryMode.DIGEST, false)).isEqualTo(AlertRoute.NONE);
        assertThat(route(candidate, AlertDeliveryMode.IMMEDIATE, true)).isEqualTo(AlertRoute.NONE);
        // 긴급인데 주요 아닌 글은 넓혀도 안 알림
        AlertCandidate urgent = new AlertCandidate(mock(Article.class), null, true, false, null, "browser", null, false);
        assertThat(route(urgent, AlertDeliveryMode.DIGEST, true)).isEqualTo(AlertRoute.NONE);
    }

    @Test
    void productFallbackUsesOnlyArticlesReadyAtDigestTime() {
        // 요약 시각 뒤 수집, 요약 시각 뒤 판정, 24시간보다 오래된 수집은 그 회차에 안 씀 (낮 틱도 같음)
        Instant afterDigestTime = DIGEST_NOW.plusSeconds(60);
        for (Instant[] times : new Instant[][] {{afterDigestTime, afterDigestTime},
                {DIGEST_NOW.minusSeconds(60), afterDigestTime},
                {DIGEST_NOW.minusSeconds(90_000), DIGEST_NOW.minusSeconds(90_000)}}) {
            DigestFixture fixture = new DigestFixture(true, productDevice(AlertDeliveryMode.DIGEST));
            when(fixture.article.getCollectedAt()).thenReturn(times[0]);
            when(fixture.article.getPublishedAt()).thenReturn(times[0]);
            when(fixture.article.getUrgentNotifiedAt()).thenReturn(times[1]);

            assertThat(fixture.sendAt(DIGEST_NOW.plusSeconds(1800))).isZero();
        }
    }

    @Test
    void digestCarriesAtMostThirtyArticlesAndClearsTheWholeRound() {
        DigestFixture fixture = new DigestFixture(true, productDevice(AlertDeliveryMode.DIGEST));
        List<DigestItem> items = LongStream.rangeClosed(1, 35)
                .mapToObj(articleId -> new DigestItem(DEVICE_ID, articleId, DIGEST_NOW.minusSeconds(60))).toList();
        List<Article> articles = items.stream().map(item -> {
            Article article = mock(Article.class);
            when(article.getId()).thenReturn(item.getId().getArticleId());
            when(article.getClassificationState()).thenReturn(mock(ArticleClassificationState.class));
            when(article.getPublishedAt()).thenReturn(DIGEST_NOW.minusSeconds(item.getId().getArticleId()));
            return article;
        }).toList();
        // 가장 오래된 35번이 악용 중이면 상한 안에 남음
        when(articles.get(34).isKev()).thenReturn(true);
        when(fixture.digestItemRepository.findAllInQueueOrder()).thenReturn(items);
        when(fixture.articleRepository.findAllById(any())).thenReturn(articles);

        assertThat(fixture.sendAt(DIGEST_NOW)).isEqualTo(1);

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(fixture.notificationRepository).save(saved.capture());
        assertThat(saved.getValue().getArticles()).hasSize(30)
                .extracting(NotificationArticle::getArticleId).contains(35L).doesNotContain(34L);
        assertThat(saved.getValue().getBody()).contains("외 5건");
        verify(fixture.digestItemRepository).deleteSent(DEVICE_ID,
                items.stream().map(item -> item.getId().getArticleId()).toList());
    }

    private static AlertRoute route(AlertCandidate candidate, AlertDeliveryMode deliveryMode, boolean isBroadened) {
        DeviceAlertSettings settings = new DeviceAlertSettings(EnumSet.noneOf(
                kr.suhsaechan.secbrief.member.constant.AlertCategory.class),
                new AlertInterests(Set.of(), Set.of("browser"), Set.of()), deliveryMode);
        return AlertRoutingPolicy.route(candidate, settings, isBroadened).route();
    }

    private static PushDevice productDevice(AlertDeliveryMode deliveryMode) {
        PushDevice device = PushDevice.create("ExponentPushToken[test]", PushPlatform.IOS, EnumSet.noneOf(
                kr.suhsaechan.secbrief.member.constant.AlertCategory.class));
        ReflectionTestUtils.setField(device, "id", DEVICE_ID);
        device.updateInterests(new AlertInterests(Set.of("chrome"), Set.of(), Set.of()));
        device.updateDigestSettings(deliveryMode, LocalTime.of(8, 0));
        return device;
    }

    // 발송 서비스 + 저장소 대역 (보냄 표시는 실제 기록기가 기기에 남김)
    private static final class DigestFixture {

        private final PushDeviceRepository pushDeviceRepository = mock(PushDeviceRepository.class);
        private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
        private final ArticleRepository articleRepository = mock(ArticleRepository.class);
        private final PushSender pushSender = mock(PushSender.class);
        private final DigestItemRepository digestItemRepository = mock(DigestItemRepository.class);
        private final Article article = mock(Article.class);
        private final boolean isBroadened;

        private DigestFixture(boolean isBroadened, PushDevice device) {
            this.isBroadened = isBroadened;
            ArticleClassificationState classification = mock(ArticleClassificationState.class);
            when(classification.getFieldCode()).thenReturn("browser");
            when(classification.isNotable()).thenReturn(true);
            when(article.getId()).thenReturn(ARTICLE_ID);
            when(article.getKind()).thenReturn(ArticleKind.VULNERABILITY);
            when(article.getClassificationState()).thenReturn(classification);
            when(article.getPublishedAt()).thenReturn(DIGEST_NOW.minusSeconds(3600));
            when(article.getCollectedAt()).thenReturn(DIGEST_NOW.minusSeconds(3600));
            when(article.getUrgentNotifiedAt()).thenReturn(DIGEST_NOW.minusSeconds(3600));
            when(article.getSourceChangeState()).thenReturn(mock(ArticleSourceChangeState.class));
            when(articleRepository.findDigestFallbackCandidates(any())).thenReturn(List.of(article));
            when(articleRepository.findAllById(any())).thenReturn(List.of(article));
            when(pushDeviceRepository.findAllWithAlertSettings()).thenReturn(List.of(device));
            when(pushDeviceRepository.findById(DEVICE_ID)).thenReturn(Optional.of(device));
            Notification notification = mock(Notification.class);
            when(notification.getId()).thenReturn(5L);
            when(notificationRepository.save(any())).thenReturn(notification);
            when(pushSender.isAvailable()).thenReturn(true);
            when(pushSender.send(any())).thenReturn(List.of(PushSendOutcome.accepted("ExponentPushToken[test]", "ticket")));
        }

        private int sendAt(Instant now) {
            TagCatalogProvider tagCatalogProvider = mock(TagCatalogProvider.class);
            when(tagCatalogProvider.getCatalog()).thenReturn(TagCatalog.of(List.of(
                    CatalogEntry.of(CatalogTagKind.PRODUCT, "chrome", "Chrome", "Chrome", null, "browser", true, 1, ""),
                    CatalogEntry.of(CatalogTagKind.FIELD, "browser", "브라우저", "브라우저", null, null, false, 1, ""))));
            StoryAlertDeduplicator deduplicator = mock(StoryAlertDeduplicator.class);
            when(deduplicator.load(anyCollection(), any())).thenReturn(StoryAlertDuplicates.none());
            // 대기분 재판정은 그대로 통과
            QueuedAlertRelevance queuedAlertRelevance = mock(QueuedAlertRelevance.class);
            when(queuedAlertRelevance.removeUnwantedDigestItems(any())).thenAnswer(invocation -> invocation.getArgument(0));
            MorningDigestService service = new MorningDigestService(digestItemRepository, pushDeviceRepository,
                    articleRepository, pushSender,
                    new MorningDigestRecorder(notificationRepository, digestItemRepository, pushDeviceRepository,
                            mock(PushDeliveryRecorder.class)),
                    tagCatalogProvider, mock(AccountAlertSettingsLookup.class), new DigestBroadening(isBroadened),
                    new ProductDigestFallback(articleRepository, notificationRepository, deduplicator),
                    queuedAlertRelevance, Clock.fixed(now, ZoneOffset.UTC));
            return service.sendDueDigests();
        }
    }
}
