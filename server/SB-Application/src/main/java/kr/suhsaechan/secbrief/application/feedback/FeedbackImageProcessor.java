package kr.suhsaechan.secbrief.application.feedback;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageResizer;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageResizer.ResizedJpegImage;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.feedback.StoredFeedbackImage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 제보 사진 처리: 다시 인코딩(긴 변 1600px JPEG, EXIF 위치 정보 등 메타데이터 제거) > 저장소 올리기 > 지우기
 * 디코드 실패는 거부(FEEDBACK_IMAGE_INVALID), 저장소가 없거나 실패하면 그 사진만 버리고 수를 셈 (글은 저장)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeedbackImageProcessor {

    private final ArticleImageResizer articleImageResizer;
    private final ArticleImageStorage articleImageStorage;
    private final FeedbackProperties feedbackProperties;

    /**
     * 전부 다시 인코딩 (하나라도 못 읽으면 거부, 저장 전에 끝내 반쯤 올라간 상태가 없게)
     */
    public List<ResizedJpegImage> reencodeAll(List<FeedbackImageUpload> imageUploads) {
        List<ResizedJpegImage> resizedImages = new ArrayList<>();
        for (FeedbackImageUpload imageUpload : imageUploads) {
            try {
                resizedImages.add(articleImageResizer.resizeToJpeg(imageUpload.originalBytes(),
                        feedbackProperties.imageLongSidePixels()));
            } catch (CustomException exception) {
                // 리사이저는 거부를 외부 오류(502)로 알림: 제보에서는 보낸 사진 문제(400)
                throw new CustomException(ErrorCode.FEEDBACK_IMAGE_INVALID, exception.getMessage());
            }
        }
        return resizedImages;
    }

    /**
     * 저장소 올리기 > 올린 사진 목록 (저장소가 없거나 실패한 사진은 빠짐, 빠진 수 = 넘긴 수 - 결과 수)
     */
    public List<StoredFeedbackImage> storeAll(List<ResizedJpegImage> resizedImages, Instant receivedAt) {
        if (resizedImages.isEmpty()) {
            return List.of();
        }
        if (!articleImageStorage.isAvailable()) {
            log.warn("[feedback image] dropped : storage not configured, count={}", resizedImages.size());
            return List.of();
        }
        List<StoredFeedbackImage> storedImages = new ArrayList<>();
        for (ResizedJpegImage resizedImage : resizedImages) {
            String objectKey = FeedbackImageObjectKey.newObjectKey(receivedAt);
            try {
                articleImageStorage.store(objectKey, resizedImage.jpegBytes());
                storedImages.add(new StoredFeedbackImage(objectKey, resizedImage.jpegBytes().length,
                        resizedImage.width(), resizedImage.height()));
            } catch (CustomException exception) {
                log.warn("[feedback image] dropped : store failed, cause={}", exception.getMessage());
            }
        }
        return storedImages;
    }

    /**
     * 사진 읽기 (관리자 화면, 없으면 RESOURCE_NOT_FOUND)
     */
    public byte[] read(String objectKey) {
        return articleImageStorage.read(objectKey)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    /**
     * 사진 지우기 (실패는 로그만: 보관 정리·저장 실패 되돌리기는 다음 기회에 다시)
     * @return 지운 수
     */
    public int deleteAll(List<String> objectKeys) {
        if (objectKeys.isEmpty() || !articleImageStorage.isAvailable()) {
            return 0;
        }
        int deletedCount = 0;
        for (String objectKey : objectKeys) {
            try {
                articleImageStorage.delete(objectKey);
                deletedCount++;
            } catch (CustomException exception) {
                log.warn("[feedback image] delete failed : cause={}", exception.getMessage());
            }
        }
        return deletedCount;
    }
}
