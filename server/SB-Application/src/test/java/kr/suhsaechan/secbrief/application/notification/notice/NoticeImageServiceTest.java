package kr.suhsaechan.secbrief.application.notification.notice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.imageio.ImageIO;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageResizer;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.NoticeImageOrphanReason;
import kr.suhsaechan.secbrief.member.entity.NoticeImageOrphan;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NoticeImageOrphanRepository;
import org.junit.jupiter.api.Test;

/**
 * 공지 이미지: 형식·크기 검증(5MB, 300px, 그림 아님), 1200px 축소 + JPEG 저장, 저장소 미설정, 지울 이미지 정리(성공 삭제·실패 남김) (#130)
 */
class NoticeImageServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T03:00:00Z");

    private final MemoryImageStorage imageStorage = new MemoryImageStorage();
    private final NoticeImageOrphanRepository orphanRepository = mock(NoticeImageOrphanRepository.class);
    private final NoticeImageService noticeImageService = new NoticeImageService(imageStorage, new ArticleImageResizer(),
            mock(NoticeDisplayRepository.class), orphanRepository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void resizesLargePngToJpegUnderNoticePrefix() throws IOException {
        StoredNoticeImage storedImage = noticeImageService.store(new NoticeImageUpload(toImageBytes(2400, 1200, "png")));

        assertThat(storedImage.width()).isEqualTo(1200);
        assertThat(storedImage.height()).isEqualTo(600);
        assertThat(storedImage.objectKey()).startsWith("notices/2026/11/").endsWith(".jpg");
        byte[] storedBytes = imageStorage.bytesByObjectKey.get(storedImage.objectKey());
        // JPEG 시작 표지 FF D8
        assertThat(storedBytes[0] & 0xFF).isEqualTo(0xFF);
        assertThat(storedBytes[1] & 0xFF).isEqualTo(0xD8);
    }

    @Test
    void rejectsInvalidTooLargeTooSmallAndUnavailableStorage() throws IOException {
        expectError(new NoticeImageUpload("<svg onload=alert(1)>".getBytes()), ErrorCode.NOTICE_IMAGE_INVALID);
        expectError(new NoticeImageUpload(new byte[NoticeImageService.MAXIMUM_UPLOAD_BYTES + 1]), ErrorCode.NOTICE_IMAGE_TOO_LARGE);
        expectError(new NoticeImageUpload(toImageBytes(200, 120, "png")), ErrorCode.NOTICE_IMAGE_INVALID);
        assertThat(imageStorage.bytesByObjectKey).isEmpty();

        imageStorage.isAvailable = false;
        expectError(new NoticeImageUpload(toImageBytes(800, 400, "jpeg")), ErrorCode.NOTICE_IMAGE_STORAGE_UNAVAILABLE);
    }

    @Test
    void deletesOrphansAndKeepsFailedOnes() {
        NoticeImageOrphan deletableOrphan = NoticeImageOrphan.of("notices/2026/11/a.jpg", NoticeImageOrphanReason.NOTICE_DELETED, NOW);
        NoticeImageOrphan failingOrphan = NoticeImageOrphan.of("notices/2026/11/b.jpg", NoticeImageOrphanReason.IMAGE_REPLACED, NOW);
        imageStorage.bytesByObjectKey.put(deletableOrphan.getObjectKey(), new byte[]{1});
        imageStorage.failingObjectKeys.add(failingOrphan.getObjectKey());
        given(orphanRepository.findAllByOrderByIdAsc(any())).willReturn(List.of(deletableOrphan, failingOrphan));

        NoticeImageCleanupResult cleanupResult = noticeImageService.cleanUpOrphanImages();

        assertThat(cleanupResult.deletedCount()).isEqualTo(1);
        assertThat(cleanupResult.remainingCount()).isEqualTo(1);
        assertThat(imageStorage.bytesByObjectKey).doesNotContainKey(deletableOrphan.getObjectKey());
        verify(orphanRepository).delete(deletableOrphan);
        verify(orphanRepository, never()).delete(failingOrphan);
        assertThat(failingOrphan.getLastFailedAt()).isEqualTo(NOW);
    }

    private void expectError(NoticeImageUpload imageUpload, ErrorCode errorCode) {
        assertThatThrownBy(() -> noticeImageService.store(imageUpload)).isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }

    private static byte[] toImageBytes(int width, int height, String formatName) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(image, formatName, imageBytes);
        return imageBytes.toByteArray();
    }

    // 메모리 저장소: 준비 여부, 지우기 실패 키
    private static class MemoryImageStorage implements ArticleImageStorage {

        private final Map<String, byte[]> bytesByObjectKey = new HashMap<>();
        private final Set<String> failingObjectKeys = new HashSet<>();
        private boolean isAvailable = true;

        @Override
        public boolean isAvailable() {
            return isAvailable;
        }

        @Override
        public void store(String objectKey, byte[] jpegBytes) {
            bytesByObjectKey.put(objectKey, jpegBytes);
        }

        @Override
        public Optional<byte[]> read(String objectKey) {
            return Optional.ofNullable(bytesByObjectKey.get(objectKey));
        }

        @Override
        public void delete(String objectKey) {
            if (failingObjectKeys.contains(objectKey)) {
                throw new CustomException(ErrorCode.IMAGE_STORAGE_ERROR, "delete failed : AccessDenied");
            }
            bytesByObjectKey.remove(objectKey);
        }
    }
}
