package kr.suhsaechan.secbrief.application.admin.story;

import java.time.Instant;
import java.util.List;

/**
 * 묶음 1행: 묶음 번호, 대표 고정 여부, 기사 수, 첫·마지막 게시일, 기사 목록 (대표 먼저 > 게시 순)
 */
public record AdminStoryRow(long storyId, boolean isLeadFixed, int articleCount, Instant firstPublishedAt,
                            Instant lastPublishedAt, List<AdminStoryArticleRow> articles) {
}
