package kr.suhsaechan.secbrief.common.review.query;

import java.util.List;

/**
 * 검토 대상 1행 + 화면 값: 나온 곳 이름, 처리 결과 이름, 처리 메뉴 (처리기가 없거나 처리한 대상이면 빈 목록), 자세히 볼 화면 (없으면 null)
 */
public record ReviewItemView(ReviewItemRow row, String originLabel, String resultLabel, List<ReviewActionView> actions,
                             String detailPath) {

    public ReviewItemView(ReviewItemRow row, String originLabel, String resultLabel, List<ReviewActionView> actions) {
        this(row, originLabel, resultLabel, actions, null);
    }

    public boolean hasActions() {
        return !actions.isEmpty();
    }
}
