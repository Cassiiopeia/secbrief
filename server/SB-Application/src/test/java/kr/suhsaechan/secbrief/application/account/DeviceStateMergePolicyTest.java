package kr.suhsaechan.secbrief.application.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import org.junit.jupiter.api.Test;

/**
 * 로그인 합치기 규칙 (설계 §4 표 줄마다): 관심 기술 합집합, 받는 방식(새 계정 기기 값·쓰던 계정 계정 값), 저장 합집합(이른 시각·300),
 * 읽음 합집합(기기 먼저·500)
 */
class DeviceStateMergePolicyTest {

    private static final Instant T1 = Instant.parse("2026-11-30T01:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T01:00:00Z");
    private static final DeliverySettings DEVICE_IMMEDIATE = new DeliverySettings(AlertDeliveryMode.IMMEDIATE, LocalTime.of(7, 30));
    private static final DeliverySettings ACCOUNT_DIGEST = new DeliverySettings(AlertDeliveryMode.DIGEST, LocalTime.of(9, 0));

    @Test
    void newAccountTakesDeviceValues() {
        RetentionDataState device = new RetentionDataState(new AlertInterests(Set.of("fortios"), Set.of("network"), Set.of()),
                DEVICE_IMMEDIATE, List.of(new SavedArticleEntry(12, T1)), List.of(12L, 9L));
        RetentionDataState emptyAccount = new RetentionDataState(AlertInterests.none(), null, List.of(), List.of());

        RetentionDataState merged = DeviceStateMergePolicy.merge(true, emptyAccount, device);

        assertThat(merged.interests()).isEqualTo(device.interests());
        assertThat(merged.deliverySettings()).isEqualTo(DEVICE_IMMEDIATE);
        assertThat(merged.savedArticles()).containsExactly(new SavedArticleEntry(12, T1));
        assertThat(merged.readArticleIds()).containsExactly(12L, 9L);
    }

    @Test
    void newAccountWithoutDeviceDigestUsesDefault() {
        RetentionDataState device = new RetentionDataState(null, null, null, null);
        RetentionDataState merged = DeviceStateMergePolicy.merge(true,
                new RetentionDataState(null, null, null, null), device);

        assertThat(merged.deliverySettings()).isEqualTo(DeviceStateMergePolicy.DEFAULT_DELIVERY_SETTINGS);
    }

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

    @Test
    void readArticlesPutDeviceFirstAndKeepRecentFiveHundred() {
        assertThat(DeviceStateMergePolicy.mergeReadArticleIds(List.of(5L, 9L), List.of(12L, 9L)))
                .containsExactly(12L, 9L, 5L);

        List<Long> accountRead = LongStream.rangeClosed(1, 500).boxed().toList();
        List<Long> merged = DeviceStateMergePolicy.mergeReadArticleIds(accountRead, List.of(9999L));
        assertThat(merged).hasSize(500).startsWith(9999L).doesNotContain(500L);
    }
}
