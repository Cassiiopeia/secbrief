package kr.suhsaechan.secbrief.application.admin.classification;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTag;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopic;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.constant.ClassificationSource;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTagService;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTopicService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 분류 현황 화면 값 조립: 숫자, 주제별 건수(카탈로그 순서 + 카탈로그에 없는 code 뒤에), 분야별 건수(많은 순), 후보 목록, 합치기 대상
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminClassificationQueryService {

    // 주제별 "최근" 건수 구간
    static final Duration RECENT_WINDOW = Duration.ofDays(30);
    static final int PENDING_PROPOSAL_LIMIT = 100;
    static final int RESOLVED_PROPOSAL_LIMIT = 20;

    private final AdminClassificationQueryRepository adminClassificationQueryRepository;
    private final AdminCatalogTopicService adminCatalogTopicService;
    private final AdminCatalogTagService adminCatalogTagService;
    private final Clock clock;

    public AdminClassificationSummary loadSummary() {
        return adminClassificationQueryRepository.loadSummary();
    }

    /** 주제별 건수: 카탈로그 주제(숨김 포함) 순서대로 0건 포함 > 카탈로그에 없는 code (예전 값) */
    public List<AdminTopicCountRow> loadTopicCountRows() {
        Map<String, long[]> countsByTopic = adminClassificationQueryRepository.loadTopicCounts(
                clock.instant().minus(RECENT_WINDOW));
        List<CatalogTopic> catalogTopics = adminCatalogTopicService.findAll();
        List<AdminTopicCountRow> rows = new ArrayList<>();
        for (CatalogTopic catalogTopic : catalogTopics) {
            long[] counts = countsByTopic.getOrDefault(catalogTopic.getCode(), new long[3]);
            rows.add(new AdminTopicCountRow(catalogTopic.getCode(), catalogTopic.getName(), catalogTopic.isVisible(),
                    counts[0], counts[1], counts[2]));
        }
        Set<String> catalogCodes = catalogTopics.stream().map(CatalogTopic::getCode).collect(Collectors.toSet());
        countsByTopic.forEach((code, counts) -> {
            if (!catalogCodes.contains(code)) {
                rows.add(new AdminTopicCountRow(code, code, false, counts[0], counts[1], counts[2]));
            }
        });
        return rows;
    }

    /** 분야별 건수 (뉴스 밖, 많은 순): 이름은 카탈로그 (없으면 code) */
    public List<AdminFieldCountRow> loadFieldCountRows() {
        Map<String, String> fieldNameByCode = toNameByCode(adminCatalogTagService.findAllByKind(CatalogTagKind.FIELD));
        return adminClassificationQueryRepository.loadFieldCounts().entrySet().stream()
                .map(entry -> toFieldCountRow(entry.getKey(), fieldNameByCode.getOrDefault(entry.getKey(), entry.getKey()),
                        entry.getValue()))
                .sorted(Comparator.comparingLong(AdminFieldCountRow::totalCount).reversed())
                .toList();
    }

    public List<AdminProposalRow> loadPendingProposals(CatalogTagKind kind) {
        return adminClassificationQueryRepository.loadPendingProposals(kind, PENDING_PROPOSAL_LIMIT);
    }

    public List<AdminProposalRow> loadResolvedProposals() {
        return adminClassificationQueryRepository.loadResolvedProposals(RESOLVED_PROPOSAL_LIMIT);
    }

    /** 합치기 대상 (종류별, 보이는·숨긴 항목 모두, 순서대로) */
    public Map<CatalogTagKind, List<AdminMergeTargetOption>> loadMergeTargetOptions() {
        Map<CatalogTagKind, List<AdminMergeTargetOption>> optionsByKind = new EnumMap<>(CatalogTagKind.class);
        optionsByKind.put(CatalogTagKind.TOPIC, adminCatalogTopicService.findAll().stream()
                .map(topic -> new AdminMergeTargetOption(topic.getCode(), topic.getName())).toList());
        for (CatalogTagKind kind : List.of(CatalogTagKind.FIELD, CatalogTagKind.PRODUCT)) {
            optionsByKind.put(kind, adminCatalogTagService.findAllByKind(kind).stream()
                    .map(tag -> new AdminMergeTargetOption(tag.getCode(), tag.getName())).toList());
        }
        return optionsByKind;
    }

    private static Map<String, String> toNameByCode(List<CatalogTag> catalogTags) {
        return catalogTags.stream().collect(Collectors.toMap(CatalogTag::getCode, CatalogTag::getName));
    }

    private static AdminFieldCountRow toFieldCountRow(String code, String name, Map<ClassificationSource, Long> countBySource) {
        long totalCount = countBySource.values().stream().mapToLong(Long::longValue).sum();
        return new AdminFieldCountRow(code, name, totalCount,
                countBySource.getOrDefault(ClassificationSource.PRODUCT, 0L),
                countBySource.getOrDefault(ClassificationSource.KEYWORD, 0L),
                countBySource.getOrDefault(ClassificationSource.AI, 0L),
                countBySource.getOrDefault(ClassificationSource.NONE, 0L));
    }
}
