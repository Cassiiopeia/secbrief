package kr.suhsaechan.secbrief.application.admin.classification;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalSource;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalStatus;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;

/**
 * 후보 1행: 종류, 이름, 나온 곳, 상태, 결과 code, 근거 기사 수, 예시 제목(최근 3개), 처음·마지막 본 때, 처리 때, 승인 기본 code
 */
public record AdminProposalRow(long id, CatalogTagKind kind, String displayName, CatalogProposalSource source,
                               CatalogProposalStatus status, String resolvedCode, long articleCount,
                               List<String> sampleTitles, Instant firstSeenAt, Instant lastSeenAt, Instant resolvedAt,
                               String suggestedCode) {

    // 근거 기사가 이만큼 쌓이면 추천 (위에 띄움)
    public static final int HIGHLIGHT_ARTICLE_COUNT = 3;

    public boolean isHighlighted() {
        return articleCount >= HIGHLIGHT_ARTICLE_COUNT;
    }
}
