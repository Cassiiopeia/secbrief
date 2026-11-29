package kr.suhsaechan.secbrief.application.notification.notice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.member.constant.NoticeDisplayStatus;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import org.junit.jupiter.api.Test;

/**
 * 공지 노출 상태 [시작, 끝) 경계, 대상 플랫폼 판정, 이미지 주소 모양 (#130)
 */
class NoticeDisplayStatusTest {

    private static final Instant STARTS_AT = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant ENDS_AT = Instant.parse("2026-12-08T00:00:00Z");

    @Test
    void decidesStatusByWindowBoundaries() {
        NoticeDisplay display = NoticeDisplay.defaultsFor(1L);
        assertThat(display.toDisplayStatus(STARTS_AT)).isEqualTo(NoticeDisplayStatus.INBOX_ONLY);

        display.changeModal(true, STARTS_AT, ENDS_AT, 10, NoticeTargetPlatform.ALL);
        assertThat(display.toDisplayStatus(STARTS_AT.minusMillis(1))).isEqualTo(NoticeDisplayStatus.SCHEDULED);
        assertThat(display.toDisplayStatus(STARTS_AT)).isEqualTo(NoticeDisplayStatus.SHOWING);
        assertThat(display.toDisplayStatus(ENDS_AT.minusMillis(1))).isEqualTo(NoticeDisplayStatus.SHOWING);
        assertThat(display.toDisplayStatus(ENDS_AT)).isEqualTo(NoticeDisplayStatus.ENDED);

        display.changeModal(true, null, null, 10, NoticeTargetPlatform.ALL);
        assertThat(display.toDisplayStatus(ENDS_AT)).isEqualTo(NoticeDisplayStatus.SHOWING);
        assertThat(display.isScheduledAt(STARTS_AT)).isFalse();
    }

    @Test
    void scheduledStartHidesNoticeEvenWithoutModal() {
        NoticeDisplay display = NoticeDisplay.defaultsFor(2L);
        display.changeModal(false, STARTS_AT, null, 0, NoticeTargetPlatform.ALL);

        assertThat(display.isScheduledAt(STARTS_AT.minusMillis(1))).isTrue();
        assertThat(display.toDisplayStatus(STARTS_AT.minusMillis(1))).isEqualTo(NoticeDisplayStatus.SCHEDULED);
        assertThat(display.isScheduledAt(STARTS_AT)).isFalse();
        assertThat(display.toDisplayStatus(STARTS_AT)).isEqualTo(NoticeDisplayStatus.INBOX_ONLY);
    }

    @Test
    void mapsRequestedPlatformToReceivableTargets() {
        assertThat(NoticeTargetPlatform.toReceivableTargets("ios")).isEqualTo(List.of(NoticeTargetPlatform.ALL, NoticeTargetPlatform.IOS));
        assertThat(NoticeTargetPlatform.toReceivableTargets("ANDROID"))
                .isEqualTo(List.of(NoticeTargetPlatform.ALL, NoticeTargetPlatform.ANDROID));
        assertThat(NoticeTargetPlatform.toReceivableTargets("WEB")).isEqualTo(List.of(NoticeTargetPlatform.ALL));
        assertThat(NoticeTargetPlatform.toReceivableTargets(null)).isEqualTo(List.of(NoticeTargetPlatform.ALL));
    }

    @Test
    void increasesContentVersionAndBuildsVersionedImagePath() {
        NoticeDisplay display = NoticeDisplay.defaultsFor(3L);
        display.increaseContentVersion();
        assertThat(display.getContentVersion()).isEqualTo(2);

        String objectKey = NoticeImagePaths.toNewObjectKey(STARTS_AT);
        assertThat(objectKey).matches("notices/2026/12/[0-9a-f-]{36}\\.jpg");
        assertThat(NoticeImagePaths.toImagePath(3L, objectKey))
                .matches("/api/v1/notices/3/image\\?v=[0-9a-f-]{36}");
        assertThat(NoticeImagePaths.toImagePath(3L, null)).isNull();
    }
}
