package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Clock;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageResizer;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageResizer.ResizedJpegImage;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.NoticeImageOrphan;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NoticeImageOrphanRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 공지 이미지: 올리기(크기 > 내용 판정·줄이기 > 저장), 읽기(앱·관리자 미리보기), 지울 이미지 정리(저장소 삭제 > 기록 삭제)
 * 기사 이미지와 같은 저장소·줄이기 부품을 씀 (객체 키 앞부분 notices/ 로 나눔)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeImageService {

    // 올리는 원본 최대 크기 (5MB, spring.servlet.multipart.max-file-size 보다 작게 둠)
    public static final int MAXIMUM_UPLOAD_BYTES = 5 * 1024 * 1024;
    // 저장본 긴 변 최대 크기 (픽셀): 모달 폭 390pt x 3배 화면
    static final int MAXIMUM_LONG_SIDE_PIXELS = 1200;
    // 줄인 뒤 긴 변 최소 크기 (픽셀): 작은 그림은 모달에서 흐리게 보임
    static final int MINIMUM_LONG_SIDE_PIXELS = 300;
    // 정리 1번에 다루는 지울 이미지 수
    static final int CLEANUP_BATCH_SIZE = 100;

    private final ArticleImageStorage imageStorage;
    private final ArticleImageResizer imageResizer;
    private final NoticeDisplayRepository noticeDisplayRepository;
    private final NoticeImageOrphanRepository noticeImageOrphanRepository;
    private final Clock clock;

    public boolean isStorageAvailable() {
        return imageStorage.isAvailable();
    }

    /**
     * 올리기: 저장소 준비 > 크기 > 디코드·줄이기(JPEG·PNG·WebP·GIF, 메타데이터 제거) > 최소 크기 > 새 키로 저장
     */
    public StoredNoticeImage store(NoticeImageUpload imageUpload) {
        if (!imageStorage.isAvailable()) {
            throw new CustomException(ErrorCode.NOTICE_IMAGE_STORAGE_UNAVAILABLE);
        }
        if (imageUpload.originalBytes().length > MAXIMUM_UPLOAD_BYTES) {
            throw new CustomException(ErrorCode.NOTICE_IMAGE_TOO_LARGE);
        }
        ResizedJpegImage resizedImage = resize(imageUpload.originalBytes());
        if (Math.max(resizedImage.width(), resizedImage.height()) < MINIMUM_LONG_SIDE_PIXELS) {
            throw new CustomException(ErrorCode.NOTICE_IMAGE_INVALID, "too small");
        }
        String objectKey = NoticeImagePaths.toNewObjectKey(clock.instant());
        imageStorage.store(objectKey, resizedImage.jpegBytes());
        log.info("[notice image] stored : width={}, height={}, bytes={}", resizedImage.width(), resizedImage.height(),
                resizedImage.jpegBytes().length);
        return new StoredNoticeImage(objectKey, resizedImage.width(), resizedImage.height());
    }

    /**
     * 공지 이미지 읽기: 없음 3가지(표시 설정 없음, 이미지 없음, 객체 없음)는 RESOURCE_NOT_FOUND
     */
    public byte[] readStoredImage(long noticeId) {
        String objectKey = noticeDisplayRepository.findById(noticeId)
                .map(NoticeDisplay::getImageObjectKey)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        if (objectKey == null) {
            throw new CustomException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (!imageStorage.isAvailable()) {
            throw new CustomException(ErrorCode.IMAGE_STORAGE_ERROR, "storage not configured");
        }
        return imageStorage.read(objectKey).orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    /**
     * 저장했지만 DB 에 남기지 못한 이미지 지우기 (실패해도 예외 없이 로그만: 원래 오류를 가리지 않게)
     */
    public void deleteUnsavedImage(StoredNoticeImage storedImage) {
        try {
            imageStorage.delete(storedImage.objectKey());
        } catch (CustomException exception) {
            log.warn("[notice image] unsaved image delete failed : code={}", exception.getErrorCode().name());
        }
    }

    /**
     * 지울 이미지 정리: 기록마다 저장소 삭제 > 성공이면 기록 삭제, 실패면 실패 시각 (저장소 미설정이면 모두 남김)
     */
    public NoticeImageCleanupResult cleanUpOrphanImages() {
        List<NoticeImageOrphan> orphans = noticeImageOrphanRepository.findAllByOrderByIdAsc(Limit.of(CLEANUP_BATCH_SIZE));
        if (orphans.isEmpty() || !imageStorage.isAvailable()) {
            return new NoticeImageCleanupResult(0, orphans.size());
        }
        int deletedCount = 0;
        int failedCount = 0;
        for (NoticeImageOrphan orphan : orphans) {
            try {
                imageStorage.delete(orphan.getObjectKey());
                noticeImageOrphanRepository.delete(orphan);
                deletedCount++;
            } catch (CustomException exception) {
                orphan.markDeleteFailed(clock.instant());
                noticeImageOrphanRepository.save(orphan);
                failedCount++;
                log.warn("[notice image] orphan delete failed : orphanId={}, code={}", orphan.getId(),
                        exception.getErrorCode().name());
            }
        }
        log.info("[notice image] orphans cleaned : deleted={}, failed={}", deletedCount, failedCount);
        return new NoticeImageCleanupResult(deletedCount, failedCount);
    }

    public long countOrphanImages() {
        return noticeImageOrphanRepository.count();
    }

    // 줄이기 거부(형식·깨짐·픽셀 수) > NOTICE_IMAGE_INVALID (원인은 detail 에)
    private ResizedJpegImage resize(byte[] originalBytes) {
        try {
            return imageResizer.resizeToJpeg(originalBytes, MAXIMUM_LONG_SIDE_PIXELS);
        } catch (CustomException exception) {
            throw new CustomException(ErrorCode.NOTICE_IMAGE_INVALID, exception.getDetail());
        }
    }
}
