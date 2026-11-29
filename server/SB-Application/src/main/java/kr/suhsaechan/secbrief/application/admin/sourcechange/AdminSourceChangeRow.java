package kr.suhsaechan.secbrief.application.admin.sourcechange;

import java.time.Instant;

/**
 * 최근 변경 1줄: 기사 번호·보이는 제목(번역 제목 > 원문 제목, 지워진 기사는 null), 종류 라벨, 이전·지금 값, 감지 시각
 */
public record AdminSourceChangeRow(Long articleId, String articleTitle, String kindLabel, String previousValue,
                                   String currentValue, Instant detectedAt) {
}
