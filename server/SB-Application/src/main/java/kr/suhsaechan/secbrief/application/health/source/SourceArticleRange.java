package kr.suhsaechan.secbrief.application.health.source;

import java.time.Instant;

/**
 * 출처 1곳 기사 시각 범위: 첫 게시, 첫 수집, 마지막 수집 (기사가 없으면 행 없음)
 */
public record SourceArticleRange(Instant firstPublishedAt, Instant firstCollectedAt, Instant lastCollectedAt) {
}
