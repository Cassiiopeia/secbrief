package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import java.util.Optional;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;

/**
 * "먼저 기존 목록, 없으면 후보" 판정 (순수 함수): 주제·분야·제품 각각 기존 code > 이름·별칭 일치 > 후보
 * 못 정하면 주제는 일반, 분야는 AI code 그대로
 */
public final class CatalogNameResolver {

    private CatalogNameResolver() {
    }

    public static CatalogNameResolution resolveTopic(String aiTopicCode, String newTopicName, TagCatalog catalog) {
        if (aiTopicCode != null && !ArticleTopicCode.GENERAL.equals(aiTopicCode)
                && catalog.hasCode(CatalogTagKind.TOPIC, aiTopicCode)) {
            return new CatalogNameResolution(aiTopicCode, null);
        }
        // 엄격하지 않은 제공자가 목록 밖 값을 낸 경우도 이름으로 봄 (예: "malware", "remoteAccess")
        String looseAiTopicName = aiTopicCode == null || catalog.hasCode(CatalogTagKind.TOPIC, aiTopicCode) ? null : aiTopicCode;
        Optional<CatalogEntry> namedTopic = Stream.of(newTopicName, looseAiTopicName)
                .map(name -> catalog.findByName(CatalogTagKind.TOPIC, name))
                .flatMap(Optional::stream)
                .filter(entry -> !ArticleTopicCode.GENERAL.equals(entry.code()))
                .findFirst();
        if (namedTopic.isPresent()) {
            return new CatalogNameResolution(namedTopic.get().code(), null);
        }
        String proposalName = toNonBlankOrNull(newTopicName) != null ? newTopicName.strip() : toNonBlankOrNull(looseAiTopicName);
        return new CatalogNameResolution(ArticleTopicCode.GENERAL, proposalName);
    }

    public static CatalogNameResolution resolveField(String aiFieldCode, String newFieldName, TagCatalog catalog) {
        if (aiFieldCode != null && !TagCatalog.OTHER_CODE.equals(aiFieldCode)
                && catalog.hasCode(CatalogTagKind.FIELD, aiFieldCode)) {
            return new CatalogNameResolution(aiFieldCode, null);
        }
        Optional<CatalogEntry> namedField = catalog.findByName(CatalogTagKind.FIELD, newFieldName)
                .filter(entry -> !TagCatalog.OTHER_CODE.equals(entry.code()));
        if (namedField.isPresent()) {
            return new CatalogNameResolution(namedField.get().code(), null);
        }
        String proposalName = toNonBlankOrNull(newFieldName);
        return new CatalogNameResolution(aiFieldCode, proposalName == null ? null : proposalName.strip());
    }

    /** 제품: 제목 속 이름이 기존 제품 이름·낱말과 같으면 후보 아님 (같으면 그 code) */
    public static CatalogNameResolution resolveProduct(String subjectName, TagCatalog catalog) {
        Optional<CatalogEntry> namedProduct = catalog.findByName(CatalogTagKind.PRODUCT, subjectName);
        if (namedProduct.isPresent()) {
            return new CatalogNameResolution(namedProduct.get().code(), null);
        }
        String proposalName = toNonBlankOrNull(subjectName);
        return new CatalogNameResolution(null, proposalName == null ? null : proposalName.strip());
    }

    private static String toNonBlankOrNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }
}
