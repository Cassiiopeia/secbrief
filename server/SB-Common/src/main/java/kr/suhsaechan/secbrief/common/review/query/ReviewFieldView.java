package kr.suhsaechan.secbrief.common.review.query;

import kr.suhsaechan.secbrief.common.review.ReviewActionField;

/**
 * 처리 폼 칸 1개 (그릴 값): 칸 정의 + 이 대상의 기본값 (없으면 null)
 */
public record ReviewFieldView(ReviewActionField field, String value) {
}
