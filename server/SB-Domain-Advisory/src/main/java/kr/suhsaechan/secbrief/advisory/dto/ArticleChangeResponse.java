package kr.suhsaechan.secbrief.advisory.dto;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;

/**
 * 원문 변경 1건 응답 (#153): 종류, 라벨(서버 단일 원본), 이전·지금 값(원문 그대로, 없던 값·설명·철회·브리핑은 null), 감지 시각
 */
public record ArticleChangeResponse(ArticleChangeKind kind, String label, String previousValue, String currentValue,
                                    Instant detectedAt) {

    public static ArticleChangeResponse from(ArticleChange articleChange) {
        return new ArticleChangeResponse(articleChange.getChangeKind(), articleChange.getChangeKind().label(),
                articleChange.getPreviousValue(), articleChange.getCurrentValue(), articleChange.getDetectedAt());
    }
}
