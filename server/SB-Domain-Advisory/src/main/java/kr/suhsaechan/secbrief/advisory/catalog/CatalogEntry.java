package kr.suhsaechan.secbrief.advisory.catalog;

import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;

/**
 * 스냅샷 안의 분류 항목 1개 (읽기 전용): 화면 값 + 분류 낱말 일치기 + AI 설명(TOPIC 만, 나머지는 빈 글자)
 */
public record CatalogEntry(CatalogTagKind kind, String code, String name, String shortName, String groupCode,
                           String fieldCode, boolean isWidelyUsed, int displayOrder, String matchTerms,
                           CatalogTermMatcher termMatcher, String aiDescription) {

    public static CatalogEntry from(CatalogTag catalogTag) {
        return of(catalogTag.getKind(), catalogTag.getCode(), catalogTag.getName(), catalogTag.getShortName(),
                catalogTag.getGroupCode(), catalogTag.getFieldCode(), catalogTag.isWidelyUsed(),
                catalogTag.getDisplayOrder(), catalogTag.getMatchTerms());
    }

    public static CatalogEntry from(CatalogTopic catalogTopic) {
        return ofTopic(catalogTopic.getCode(), catalogTopic.getName(), catalogTopic.getShortName(),
                catalogTopic.getDisplayOrder(), catalogTopic.getMatchTerms(), catalogTopic.getAiDescription());
    }

    /** 값 > 항목 (낱말 일치기를 함께 만듦) */
    public static CatalogEntry of(CatalogTagKind kind, String code, String name, String shortName, String groupCode,
                                  String fieldCode, boolean isWidelyUsed, int displayOrder, String matchTerms) {
        return new CatalogEntry(kind, code, name, shortName, groupCode, fieldCode, isWidelyUsed, displayOrder,
                matchTerms == null ? "" : matchTerms, CatalogTermMatcher.of(matchTerms), "");
    }

    /** 주제 값 > 항목 (묶음·분야·널리 씀 없음) */
    public static CatalogEntry ofTopic(String code, String name, String shortName, int displayOrder, String matchTerms,
                                       String aiDescription) {
        return new CatalogEntry(CatalogTagKind.TOPIC, code, name, shortName, null, null, false, displayOrder,
                matchTerms == null ? "" : matchTerms, CatalogTermMatcher.of(matchTerms),
                aiDescription == null ? "" : aiDescription);
    }

    /** 이름이 이 항목을 가리키는지: code·이름·짧은 이름·강한 낱말 중 비교 값이 같은 것이 있음 */
    public boolean isNamedAs(String name) {
        String normalizedName = CatalogNameNormalizer.normalize(name);
        if (normalizedName.isEmpty()) {
            return false;
        }
        return Stream.concat(Stream.of(code, this.name, shortName), termMatcher.getStrongTerms().stream())
                .anyMatch(candidate -> CatalogNameNormalizer.normalize(candidate).equals(normalizedName));
    }
}
