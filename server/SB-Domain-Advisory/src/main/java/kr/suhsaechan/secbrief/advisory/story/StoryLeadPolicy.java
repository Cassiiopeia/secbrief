package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;

/**
 * 묶음 대표 고르기 (순수 함수): 공지 > 취약점 기록 > 뉴스, 같으면 브리핑 있음 > 먼저 게시 > id 작은 것
 * 공식 자료를 대표로 두고, 뉴스끼리는 첫 보도를 대표로
 */
public final class StoryLeadPolicy {

    private static final Comparator<StoryLeadCandidate> LEAD_ORDER = Comparator
            .comparingInt((StoryLeadCandidate candidate) -> toKindRank(candidate.kind()))
            .thenComparing(candidate -> !candidate.hasBrief())
            .thenComparing(StoryLeadCandidate::publishedAt)
            .thenComparingLong(StoryLeadCandidate::articleId);

    private StoryLeadPolicy() {
    }

    /** 대표 기사 id (후보가 비면 예외: 묶음에는 항상 2건 이상) */
    public static long chooseLeadArticleId(List<StoryLeadCandidate> candidates) {
        return candidates.stream().min(LEAD_ORDER).orElseThrow().articleId();
    }

    // 종류 순위: 공지 0, 취약점 기록 1, 뉴스 2
    private static int toKindRank(ArticleKind kind) {
        return switch (kind) {
            case ADVISORY -> 0;
            case VULNERABILITY -> 1;
            case NEWS, PAPER -> 2;
        };
    }

    /** 대표 후보 1건: 기사 id, 종류, 브리핑 있음, 게시일 */
    public record StoryLeadCandidate(long articleId, ArticleKind kind, boolean hasBrief, Instant publishedAt) {
    }
}
