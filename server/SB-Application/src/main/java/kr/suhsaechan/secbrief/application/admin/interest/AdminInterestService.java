package kr.suhsaechan.secbrief.application.admin.interest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 관심 기술·분류 현황 (#129): 구독 순위(상위 50개), 최근 30일 분야 분포와 "그 밖" 비율, 분류 근거, 다시 분류 기록(최근 10건)
 */
@Service
@RequiredArgsConstructor
public class AdminInterestService {

    // 분야 분포 "그 밖" 코드 (catalog_tag FIELD 시드)
    static final String OTHER_FIELD_CODE = "other";
    private static final int SUBSCRIPTION_LIMIT = 50;
    private static final int RECLASSIFY_RUN_LIMIT = 10;
    private static final Duration CLASSIFICATION_DURATION = Duration.ofDays(30);

    private final AdminInterestQueryRepository adminInterestQueryRepository;
    private final Clock clock;

    public AdminInterestOverview loadOverview() {
        Instant since = clock.instant().minus(CLASSIFICATION_DURATION);
        AdminInterestDeviceCounts deviceCounts = adminInterestQueryRepository.countDevices();
        List<AdminClassificationRow> fieldCounts = adminInterestQueryRepository.countByField(since);
        // 비율 분모: 분야를 정하는 글만 (분류하지 않는 글 제외)
        long classifiedArticleCount = fieldCounts.stream()
                .filter(row -> !AdminInterestQueryRepository.UNCLASSIFIED_FIELD_CODE.equals(row.fieldCode()))
                .mapToLong(AdminClassificationRow::articleCount).sum();
        List<AdminClassificationRow> classificationRows = fieldCounts.stream()
                .map(row -> new AdminClassificationRow(row.fieldCode(), row.fieldName(), row.articleCount(),
                        AdminInterestQueryRepository.UNCLASSIFIED_FIELD_CODE.equals(row.fieldCode())
                                ? 0 : toPercent(row.articleCount(), classifiedArticleCount)))
                .toList();
        long otherFieldCount = fieldCounts.stream().filter(row -> OTHER_FIELD_CODE.equals(row.fieldCode()))
                .mapToLong(AdminClassificationRow::articleCount).sum();
        return new AdminInterestOverview(deviceCounts,
                adminInterestQueryRepository.findSubscriptions(SUBSCRIPTION_LIMIT), classificationRows,
                toPercent(otherFieldCount, classifiedArticleCount),
                adminInterestQueryRepository.countByClassificationSource(since),
                adminInterestQueryRepository.findReclassifyRuns(RECLASSIFY_RUN_LIMIT));
    }

    private static long toPercent(long count, long totalCount) {
        return totalCount == 0 ? 0 : Math.round(count * 100.0 / totalCount);
    }
}
