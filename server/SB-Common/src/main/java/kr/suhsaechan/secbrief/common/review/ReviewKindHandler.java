package kr.suhsaechan.secbrief.common.review;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.common.review.query.ReviewItemRow;

/**
 * 검토 큐 종류별 처리기 (확장 지점, 스프링 빈 1개 = review_kind 행 1개): 처리 메뉴 동작 목록 + 동작 실행
 * 대기 확인·잠금·무시·결과 표시·처리 기록·감사는 ReviewQueueService 가 함 (처리기는 종류별 일만)
 */
public interface ReviewKindHandler {

    /** review_kind.code */
    String getKindCode();

    /** 처리 메뉴 동작 (순서대로, 무시는 ReviewAction.ignore), 화면을 그릴 때마다 부름 (선택지가 최신) */
    List<ReviewAction> getActions();

    /** 무시 밖 동작 실행 (ReviewQueueService 트랜잭션 안, 대기 확인 뒤), 거부는 CustomException */
    ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input);

    /** 폼 칸 기본값 (칸 이름 > 값) */
    default Map<String, String> toDefaultValues(ReviewItemRow item) {
        return Map.of();
    }

    /** 나온 곳 > 화면 이름 (없으면 null) */
    default String toOriginLabel(String origin) {
        return null;
    }

    /** 대상을 자세히 볼 관리자 화면 (없으면 null: 대기·처리한 표의 이름이 링크) */
    default String toDetailPath(ReviewItemRow item) {
        return null;
    }

    /** 무시 감사 설명 */
    default String toIgnoreDetail(ReviewItem item) {
        return "kind=" + item.getKindCode();
    }
}
