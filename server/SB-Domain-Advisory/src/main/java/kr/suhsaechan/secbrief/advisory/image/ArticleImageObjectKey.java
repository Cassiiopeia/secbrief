package kr.suhsaechan.secbrief.advisory.image;

import java.time.Instant;
import java.time.ZonedDateTime;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 기사 대표 이미지 객체 키: articles/{yyyy}/{MM}/{articleId}.jpg (수집 시각의 서울 연·월), 작은 폭 사본은 옆에 _w{폭}.jpg
 * 공개 콘텐츠라 추측 불가능할 필요 없음, 같은 기사는 항상 같은 키 (다시 저장하면 덮어씀)
 */
public final class ArticleImageObjectKey {

    private static final String OBJECT_KEY_FORMAT = "articles/%04d/%02d/%d.jpg";
    private static final String JPEG_EXTENSION = ".jpg";
    // 작은 크기 사본 키 접미사: articles/2026/11/1703.jpg > articles/2026/11/1703_w240.jpg (#134)
    private static final String NARROWED_SUFFIX_FORMAT = "_w%d.jpg";

    private ArticleImageObjectKey() {
    }

    public static String toObjectKey(Long articleId, Instant collectedAt) {
        ZonedDateTime seoulCollectedAt = collectedAt.atZone(SeoulCalendar.SEOUL);
        return OBJECT_KEY_FORMAT.formatted(seoulCollectedAt.getYear(), seoulCollectedAt.getMonthValue(), articleId);
    }

    /**
     * 저장본 키 > 폭 widthPixels 사본 키 (저장본 키가 .jpg 로 끝나지 않으면 끝에 접미사만 붙임)
     */
    public static String toNarrowedObjectKey(String storedObjectKey, int widthPixels) {
        String baseKey = storedObjectKey.endsWith(JPEG_EXTENSION)
                ? storedObjectKey.substring(0, storedObjectKey.length() - JPEG_EXTENSION.length())
                : storedObjectKey;
        return baseKey + NARROWED_SUFFIX_FORMAT.formatted(widthPixels);
    }
}
