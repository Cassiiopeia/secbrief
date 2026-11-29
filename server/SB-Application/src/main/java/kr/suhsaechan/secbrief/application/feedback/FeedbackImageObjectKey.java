package kr.suhsaechan.secbrief.application.feedback;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.UUID;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 제보 사진 객체 키: feedback/{yyyy}/{MM}/{uuid}.jpg (받은 시각의 서울 연·월, 기사 이미지 articles/ 와 같은 버킷)
 * 비공개 사진이라 추측할 수 없는 임의 이름
 */
public final class FeedbackImageObjectKey {

    public static final String OBJECT_KEY_PREFIX = "feedback/";
    private static final String OBJECT_KEY_FORMAT = OBJECT_KEY_PREFIX + "%04d/%02d/%s.jpg";

    private FeedbackImageObjectKey() {
    }

    public static String newObjectKey(Instant receivedAt) {
        ZonedDateTime seoulReceivedAt = receivedAt.atZone(SeoulCalendar.SEOUL);
        return OBJECT_KEY_FORMAT.formatted(seoulReceivedAt.getYear(), seoulReceivedAt.getMonthValue(), UUID.randomUUID());
    }
}
