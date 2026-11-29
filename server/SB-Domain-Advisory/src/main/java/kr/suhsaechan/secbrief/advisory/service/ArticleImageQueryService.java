package kr.suhsaechan.secbrief.advisory.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageNarrower;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageObjectKey;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageWidthPolicy;
import kr.suhsaechan.secbrief.advisory.image.ServedArticleImage;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.ExceptionLogText;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 기사 대표 이미지 읽기: 메모리 캐시 > 저장된 객체 키 조회 > 저장소에서 JPEG (작은 폭은 사본, 없으면 저장본을 줄여 저장 1회, #134)
 * 없음 3가지(기사 없음, 저장 전(STORED 아님), 객체 없음)는 RESOURCE_NOT_FOUND, 저장소 장애는 IMAGE_STORAGE_ERROR (둘 다 캐시하지 않음)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleImageQueryService {

    // 메모리 캐시 상한 (32MB, 바이트 합): 저장본 약 25KB 기준 1천 장 남짓, 저장 뒤 바뀌지 않는 이미지라 시간 만료 없음
    static final long MAXIMUM_CACHED_IMAGE_BYTES = 32L * 1024 * 1024;

    private final ArticleRepository articleRepository;
    private final ArticleImageStorage articleImageStorage;
    private final ArticleImageNarrower articleImageNarrower;
    // (기사 ID, 폭) > 내려줄 이미지 (같은 키 동시 요청은 저장소를 1번만 읽음)
    private final Cache<ServedImageKey, ServedArticleImage> servedImageByKey = Caffeine.newBuilder()
            .maximumWeight(MAXIMUM_CACHED_IMAGE_BYTES)
            .weigher((ServedImageKey key, ServedArticleImage image) -> image.jpegBytes().length)
            .build();

    /**
     * 기사 이미지 1장: 요청 폭 > 허용 폭으로 맞춤 > 캐시에 없으면 저장소에서 읽음
     */
    public ServedArticleImage findStoredImage(Long articleId, Integer requestedWidthPixels) {
        int servedWidthPixels = ArticleImageWidthPolicy.toServedWidthPixels(requestedWidthPixels);
        return servedImageByKey.get(new ServedImageKey(articleId, servedWidthPixels), this::loadServedImage);
    }

    // 객체 키 조회 > 저장본 폭이면 저장본, 작은 폭이면 사본 (없으면 만들어 저장)
    private ServedArticleImage loadServedImage(ServedImageKey key) {
        String storedObjectKey = articleRepository.findStoredImageObjectKey(key.articleId())
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!articleImageStorage.isAvailable()) {
            throw new CustomException(ErrorCode.IMAGE_STORAGE_ERROR, "storage not configured");
        }
        if (ArticleImageWidthPolicy.isStoredWidth(key.widthPixels())) {
            return ServedArticleImage.of(readStoredImage(storedObjectKey));
        }
        String narrowedObjectKey = ArticleImageObjectKey.toNarrowedObjectKey(storedObjectKey, key.widthPixels());
        return ServedArticleImage.of(articleImageStorage.read(narrowedObjectKey)
                .orElseGet(() -> createNarrowedImage(storedObjectKey, narrowedObjectKey, key.widthPixels())));
    }

    // 저장본 > 줄인 사본 > 저장 (저장 실패해도 이번 응답은 줄인 사본으로, 다음 캐시 비움 뒤 다시 시도)
    private byte[] createNarrowedImage(String storedObjectKey, String narrowedObjectKey, int widthPixels) {
        byte[] narrowedJpegBytes = articleImageNarrower.toNarrowedJpeg(readStoredImage(storedObjectKey), widthPixels);
        try {
            articleImageStorage.store(narrowedObjectKey, narrowedJpegBytes);
        } catch (CustomException exception) {
            log.warn("[article image] narrowed store failed 502 : width={}, cause={}",
                    widthPixels, ExceptionLogText.toLogCause(exception));
        }
        return narrowedJpegBytes;
    }

    private byte[] readStoredImage(String storedObjectKey) {
        return articleImageStorage.read(storedObjectKey)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private record ServedImageKey(Long articleId, int widthPixels) {
    }
}
