package kr.suhsaechan.secbrief.advisory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;
import javax.imageio.ImageIO;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageNarrower;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.advisory.image.ServedArticleImage;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 이미지 읽기 (#134): 저장본·사본 선택, 사본 없으면 만들어 저장 1회, 메모리 캐시(두 번째부터 DB·저장소 안 읽음), 없음·장애는 캐시 안 함
 * 저장소·DB 는 가짜, 사본 만들기는 실제 구현
 */
class ArticleImageQueryServiceTest {

    private static final long ARTICLE_ID = 1703L;
    private static final String STORED_OBJECT_KEY = "articles/2026/11/1703.jpg";
    private static final String NARROWED_OBJECT_KEY = "articles/2026/11/1703_w240.jpg";

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleImageStorage articleImageStorage = mock(ArticleImageStorage.class);
    private final ArticleImageQueryService service =
            new ArticleImageQueryService(articleRepository, articleImageStorage, new ArticleImageNarrower());

    private byte[] storedJpegBytes;

    @BeforeEach
    void givenStoredImage() throws IOException {
        storedJpegBytes = toJpeg(800, 418);
        when(articleRepository.findStoredImageObjectKey(ARTICLE_ID)).thenReturn(Optional.of(STORED_OBJECT_KEY));
        when(articleImageStorage.isAvailable()).thenReturn(true);
        when(articleImageStorage.read(STORED_OBJECT_KEY)).thenReturn(Optional.of(storedJpegBytes));
        when(articleImageStorage.read(NARROWED_OBJECT_KEY)).thenReturn(Optional.empty());
    }

    @Test
    void servesStoredImageOnceThenFromMemory() {
        ServedArticleImage firstImage = service.findStoredImage(ARTICLE_ID, null);
        ServedArticleImage secondImage = service.findStoredImage(ARTICLE_ID, 800);

        assertThat(firstImage.jpegBytes()).isEqualTo(storedJpegBytes);
        assertThat(secondImage).isSameAs(firstImage);
        assertThat(firstImage.entityTag()).matches("\"[0-9a-f]{32}\"");
        verify(articleRepository, times(1)).findStoredImageObjectKey(ARTICLE_ID);
        verify(articleImageStorage, times(1)).read(STORED_OBJECT_KEY);
        verify(articleImageStorage, never()).store(anyString(), any());
    }

    @Test
    void createsNarrowedCopyOnceAndStoresIt() throws IOException {
        ServedArticleImage narrowedImage = service.findStoredImage(ARTICLE_ID, 200);
        service.findStoredImage(ARTICLE_ID, 240);

        assertThat(decode(narrowedImage.jpegBytes()).getWidth()).isEqualTo(240);
        ArgumentCaptor<byte[]> storedNarrowedBytes = ArgumentCaptor.forClass(byte[].class);
        verify(articleImageStorage, times(1)).store(eq(NARROWED_OBJECT_KEY), storedNarrowedBytes.capture());
        assertThat(storedNarrowedBytes.getValue()).isEqualTo(narrowedImage.jpegBytes());
        assertThat(narrowedImage.entityTag()).isNotEqualTo(ServedArticleImage.of(storedJpegBytes).entityTag());
    }

    @Test
    void readsExistingNarrowedCopyWithoutResizing() {
        byte[] narrowedJpegBytes = {(byte) 0xff, (byte) 0xd8, 7};
        when(articleImageStorage.read(NARROWED_OBJECT_KEY)).thenReturn(Optional.of(narrowedJpegBytes));

        assertThat(service.findStoredImage(ARTICLE_ID, 240).jpegBytes()).isEqualTo(narrowedJpegBytes);
        verify(articleImageStorage, never()).read(STORED_OBJECT_KEY);
        verify(articleImageStorage, never()).store(anyString(), any());
    }

    @Test
    void servesNarrowedCopyEvenWhenStoringItFails() throws IOException {
        doThrow(new CustomException(ErrorCode.IMAGE_STORAGE_ERROR, "store failed : IOException"))
                .when(articleImageStorage).store(eq(NARROWED_OBJECT_KEY), any());

        assertThat(decode(service.findStoredImage(ARTICLE_ID, 240).jpegBytes()).getWidth()).isEqualTo(240);
    }

    @Test
    void doesNotCacheMissingImage() {
        when(articleRepository.findStoredImageObjectKey(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findStoredImage(2L, null))
                .extracting("errorCode").isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThatThrownBy(() -> service.findStoredImage(2L, null))
                .extracting("errorCode").isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(articleRepository, times(2)).findStoredImageObjectKey(2L);
    }

    @Test
    void storageNotConfiguredIsStorageError() {
        when(articleImageStorage.isAvailable()).thenReturn(false);

        assertThatThrownBy(() -> service.findStoredImage(ARTICLE_ID, null))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_STORAGE_ERROR);
    }

    private static byte[] toJpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(30, 90, 200));
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        ByteArrayOutputStream jpegBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", jpegBytes);
        return jpegBytes.toByteArray();
    }

    private static BufferedImage decode(byte[] jpegBytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(jpegBytes));
    }
}
