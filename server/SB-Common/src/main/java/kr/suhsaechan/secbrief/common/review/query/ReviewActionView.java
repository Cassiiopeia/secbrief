package kr.suhsaechan.secbrief.common.review.query;

import java.util.List;
import kr.suhsaechan.secbrief.common.review.ReviewAction;

/**
 * 처리 메뉴 폼 1개 (그릴 값): 동작 정의 + 이 대상으로 채운 확인 문구 + 칸 값
 */
public record ReviewActionView(ReviewAction action, String confirmMessage, List<ReviewFieldView> fields) {
}
