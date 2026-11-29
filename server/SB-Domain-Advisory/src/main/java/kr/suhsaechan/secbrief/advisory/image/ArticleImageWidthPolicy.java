package kr.suhsaechan.secbrief.advisory.image;

import java.util.List;

/**
 * 기사 이미지 내려줄 폭: 요청 폭 > 허용 폭 3개 중 하나 (거부하지 않고 맞춤, PageSizePolicy 와 같은 방식, #134)
 * 허용 폭이 정해져 있어 사본·캐시 키가 늘지 않음
 */
public final class ArticleImageWidthPolicy {

    // 저장본 폭 (긴 변 800px 저장본 그대로)
    public static final int STORED_WIDTH_PIXELS = ArticleImageResizer.MAXIMUM_LONG_SIDE_PIXELS;
    // 작은 사본 폭 2개 (픽셀, 작은 순): 목록 썸네일(약 58pt x 3배) 240, 중간 카드 480
    public static final List<Integer> NARROWED_WIDTHS_PIXELS = List.of(240, 480);

    private ArticleImageWidthPolicy() {
    }

    /**
     * 요청 폭 > 내려줄 폭: 없음·1 미만·가장 큰 사본 폭 초과 > 저장본 폭, 그 밖 > 요청 이상인 가장 작은 사본 폭
     */
    public static int toServedWidthPixels(Integer requestedWidthPixels) {
        if (requestedWidthPixels == null || requestedWidthPixels < 1) {
            return STORED_WIDTH_PIXELS;
        }
        return NARROWED_WIDTHS_PIXELS.stream()
                .filter(narrowedWidthPixels -> narrowedWidthPixels >= requestedWidthPixels)
                .findFirst()
                .orElse(STORED_WIDTH_PIXELS);
    }

    /** 저장본을 그대로 내려주는 폭인지 */
    public static boolean isStoredWidth(int servedWidthPixels) {
        return servedWidthPixels == STORED_WIDTH_PIXELS;
    }
}
