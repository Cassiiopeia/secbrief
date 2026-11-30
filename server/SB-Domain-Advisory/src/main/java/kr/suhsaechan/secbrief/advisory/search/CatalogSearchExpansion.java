package kr.suhsaechan.secbrief.advisory.search;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.service.ArticleSpecifications;
import org.springframework.data.jpa.domain.Specification;

/**
 * 검색어 > 카탈로그 별칭 넓히기 (#166, 별칭 원본 = 분류 카탈로그 match_terms): 가리키는 제품·분야 code + 그 항목 이름·강한 낱말
 * 가리킴 판정은 분류와 같은 CatalogEntry.isNamedAs (code·이름·짧은 이름·강한 낱말), 아무 항목도 안 가리키면 글자 일치 그대로
 */
public record CatalogSearchExpansion(List<String> productCodes, List<String> fieldCodes, List<String> extraTerms) {

    // 넓히는 종류 2개: 제품, 기술 분야
    private static final List<CatalogTagKind> EXPANDED_KINDS = List.of(CatalogTagKind.PRODUCT, CatalogTagKind.FIELD);
    // 더하는 낱말: 3자 이상, 8개까지 (짧은 낱말은 엉뚱한 제목까지 걸림)
    private static final int MINIMUM_EXTRA_TERM_LENGTH = 3;
    private static final int MAXIMUM_EXTRA_TERM_COUNT = 8;

    /** 검색어가 가리키는 항목 찾기 (CVE 번호 질의는 넓히지 않음) */
    public static CatalogSearchExpansion of(TagCatalog catalog, String searchText) {
        if (ArticleSearchQueryPolicy.isCveIdQuery(searchText)) {
            return new CatalogSearchExpansion(List.of(), List.of(), List.of());
        }
        List<CatalogEntry> namedEntries = EXPANDED_KINDS.stream()
                .flatMap(kind -> catalog.findAllByKind(kind).stream())
                .filter(entry -> entry.isNamedAs(searchText))
                .toList();
        String lowerCaseSearchText = searchText.toLowerCase(Locale.ROOT);
        Set<String> extraTerms = new LinkedHashSet<>();
        namedEntries.forEach(entry -> Stream.concat(Stream.of(entry.name()), entry.termMatcher().getStrongTerms().stream())
                .map(term -> term.strip().toLowerCase(Locale.ROOT))
                .filter(term -> term.length() >= MINIMUM_EXTRA_TERM_LENGTH && !term.equals(lowerCaseSearchText))
                .forEach(extraTerms::add));
        return new CatalogSearchExpansion(toCodes(namedEntries, CatalogTagKind.PRODUCT), toCodes(namedEntries, CatalogTagKind.FIELD),
                extraTerms.stream().limit(MAXIMUM_EXTRA_TERM_COUNT).toList());
    }

    public boolean isEmpty() {
        return productCodes.isEmpty() && fieldCodes.isEmpty();
    }

    /** 글자 일치 조건 + (가리키는 항목이 있으면) 제품·분야 code 또는 항목 낱말 포함 */
    public Specification<Article> toSpecification(String searchText) {
        Specification<Article> specification = ArticleSpecifications.containsSearchText(searchText);
        if (isEmpty()) {
            return specification;
        }
        List<Specification<Article>> alternatives = new ArrayList<>();
        if (!productCodes.isEmpty()) {
            alternatives.add(ArticleSpecifications.hasProductCodeIn(productCodes));
        }
        if (!fieldCodes.isEmpty()) {
            alternatives.add(ArticleSpecifications.hasFieldCodeIn(fieldCodes));
        }
        extraTerms.forEach(term -> alternatives.add(ArticleSpecifications.containsSearchText(term)));
        for (Specification<Article> alternative : alternatives) {
            specification = specification.or(alternative);
        }
        return specification;
    }

    private static List<String> toCodes(List<CatalogEntry> entries, CatalogTagKind kind) {
        return entries.stream().filter(entry -> entry.kind() == kind).map(CatalogEntry::code).distinct().toList();
    }
}
