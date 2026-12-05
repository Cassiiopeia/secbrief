package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;

/**
 * 로그인 때 기기 상태 > 계정 합치기 규칙 (설계 §4): 관심 기술·저장·읽음 합집합, 받는 방식은 새 계정만 기기 값
 * 저장은 같은 기사면 이른 저장 시각, 300개 넘으면 오래된 것부터 버림 / 읽음은 기기 먼저 + 계정, 최근 500
 * 카탈로그에 없는 관심 기술 거르기·없는 기사 빼기는 저장 단계가 함 (이 규칙은 값만 합침)
 */
public final class DeviceStateMergePolicy {

    public static final int MAXIMUM_SAVED_ARTICLE_COUNT = 300;
    public static final int MAXIMUM_READ_ARTICLE_COUNT = 500;
    // 새 계정에 기기가 받는 방식을 안 보냈을 때 (PushDevice 기본값과 같음)
    static final DeliverySettings DEFAULT_DELIVERY_SETTINGS =
            new DeliverySettings(AlertDeliveryMode.DIGEST, PushDevice.DEFAULT_DIGEST_TIME);

    // 최근 저장 먼저 (같은 시각은 번호 큰 쪽 먼저)
    private static final Comparator<SavedArticleEntry> NEWEST_SAVED_FIRST = Comparator
            .comparing(SavedArticleEntry::savedAt).reversed()
            .thenComparing(Comparator.comparingLong(SavedArticleEntry::articleId).reversed());

    private DeviceStateMergePolicy() {
    }

    /**
     * 계정 상태 + 기기 상태 > 합친 상태 (isNewAccount: 이번 로그인으로 만든 계정)
     */
    public static RetentionDataState merge(boolean isNewAccount, RetentionDataState accountState,
                                           RetentionDataState deviceState) {
        return new RetentionDataState(
                mergeInterests(accountState.interests(), deviceState.interests()),
                mergeDeliverySettings(isNewAccount, accountState.deliverySettings(), deviceState.deliverySettings()),
                mergeSavedArticles(accountState.savedArticles(), deviceState.savedArticles()),
                mergeReadArticleIds(accountState.readArticleIds(), deviceState.readArticleIds()));
    }

    static AlertInterests mergeInterests(AlertInterests accountInterests, AlertInterests deviceInterests) {
        return new AlertInterests(union(accountInterests.productCodes(), deviceInterests.productCodes()),
                union(accountInterests.fieldCodes(), deviceInterests.fieldCodes()),
                union(accountInterests.ecosystemCodes(), deviceInterests.ecosystemCodes()));
    }

    // 새 계정: 기기 값 (없으면 기본값), 쓰던 계정: 계정 값 유지
    static DeliverySettings mergeDeliverySettings(boolean isNewAccount, DeliverySettings accountSettings,
                                                  DeliverySettings deviceSettings) {
        if (isNewAccount) {
            return deviceSettings != null ? deviceSettings : DEFAULT_DELIVERY_SETTINGS;
        }
        return accountSettings != null ? accountSettings : DEFAULT_DELIVERY_SETTINGS;
    }

    static List<SavedArticleEntry> mergeSavedArticles(List<SavedArticleEntry> accountSavedArticles,
                                                      List<SavedArticleEntry> deviceSavedArticles) {
        Map<Long, Instant> earliestSavedAtByArticleId = new HashMap<>();
        for (List<SavedArticleEntry> savedArticles : List.of(accountSavedArticles, deviceSavedArticles)) {
            for (SavedArticleEntry savedArticle : savedArticles) {
                earliestSavedAtByArticleId.merge(savedArticle.articleId(), savedArticle.savedAt(),
                        (current, candidate) -> candidate.isBefore(current) ? candidate : current);
            }
        }
        return earliestSavedAtByArticleId.entrySet().stream()
                .map(entry -> new SavedArticleEntry(entry.getKey(), entry.getValue()))
                .sorted(NEWEST_SAVED_FIRST)
                .limit(MAXIMUM_SAVED_ARTICLE_COUNT)
                .toList();
    }

    // 이 기기에서 읽은 순서를 앞에 (방금 쓰던 기기), 그 뒤 계정 기록
    static List<Long> mergeReadArticleIds(List<Long> accountReadArticleIds, List<Long> deviceReadArticleIds) {
        Set<Long> mergedArticleIds = new LinkedHashSet<>(deviceReadArticleIds);
        mergedArticleIds.addAll(accountReadArticleIds);
        return mergedArticleIds.stream().limit(MAXIMUM_READ_ARTICLE_COUNT).toList();
    }

    private static Set<String> union(Set<String> first, Set<String> second) {
        Set<String> merged = new LinkedHashSet<>(first);
        merged.addAll(second);
        return merged;
    }
}
