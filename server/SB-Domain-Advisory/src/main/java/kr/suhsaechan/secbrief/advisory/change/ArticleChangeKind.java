package kr.suhsaechan.secbrief.advisory.change;

import java.util.Arrays;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;

/**
 * 원문 변경 종류 10개 (article_change.change_kind) + 화면 라벨 단일 원본 (앱·관리자는 서버가 준 라벨을 그대로 씀)
 * 사실 값 6개는 SourceFactLabel 과 같은 라벨, 그 밖 4개: 원문 설명, 철회, 브리핑 다시 씀, KEV 등재
 */
public enum ArticleChangeKind {
    CVSS_SCORE(SourceFactLabel.CVSS_SCORE),
    CVSS_VERSION(SourceFactLabel.CVSS_VERSION),
    CVSS_VECTOR(SourceFactLabel.CVSS_VECTOR),
    SEVERITY(SourceFactLabel.SEVERITY),
    WEAKNESS(SourceFactLabel.WEAKNESS),
    AFFECTED_PRODUCT(SourceFactLabel.AFFECTED_PRODUCT),
    // 값 없이 기록 (본문을 옮겨 싣지 않음)
    DESCRIPTION("원문 설명"),
    WITHDRAWN("철회"),
    BRIEF_REWRITTEN("AI 브리핑"),
    // 값 없이 기록: 악용 확인(CISA KEV) 등재 (#327)
    KEV_LISTED("악용 확인 등재");

    private final String label;

    ArticleChangeKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 사실 값 라벨 > 변경 종류 (사실 값 6개 밖의 라벨은 비어 있음) */
    public static Optional<ArticleChangeKind> fromFactLabel(String factLabel) {
        return Arrays.stream(values())
                .filter(kind -> kind.ordinal() <= AFFECTED_PRODUCT.ordinal() && kind.label.equals(factLabel))
                .findFirst();
    }

    /** 사실 값 변경인지 (이전 > 지금 값을 보여 줌) */
    public boolean isFactChange() {
        return ordinal() <= AFFECTED_PRODUCT.ordinal();
    }
}
