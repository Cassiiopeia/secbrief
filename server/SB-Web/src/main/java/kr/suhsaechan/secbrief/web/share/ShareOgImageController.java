package kr.suhsaechan.secbrief.web.share;

import java.time.Duration;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

/**
 * 링크 미리보기 그림 (인증 없음, PNG 1200x630): /a/{id}/og.png > 기사 그림(ETag, 304), 없는·잘못된 id > 기본 그림 404, 기본 그림 경로
 */
@RestController
@RequiredArgsConstructor
public class ShareOgImageController {

    // 제목 번역·분류가 늦게 바뀔 수 있어 1시간 (ETag 로 다시 확인)
    private static final CacheControl ARTICLE_IMAGE_CACHE = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();
    // 없는 기사·그리기 실패 대체는 곧 바뀔 수 있어 1분
    private static final CacheControl FALLBACK_IMAGE_CACHE = CacheControl.maxAge(Duration.ofMinutes(1)).cachePublic();
    private static final CacheControl DEFAULT_IMAGE_CACHE = CacheControl.maxAge(Duration.ofDays(1)).cachePublic();

    private final SharedArticleLookup sharedArticleLookup;
    private final ShareOgImageProvider shareOgImageProvider;

    @GetMapping(SharePaths.ARTICLE_OG_IMAGE)
    public ResponseEntity<byte[]> getArticleOgImage(@PathVariable String articleId, WebRequest webRequest) {
        Optional<ArticleSharePreview> sharePreview = sharedArticleLookup.findSharePreview(articleId);
        if (sharePreview.isEmpty()) {
            return toPngResponse(HttpStatus.NOT_FOUND, FALLBACK_IMAGE_CACHE, shareOgImageProvider.getDefaultImage());
        }
        // 값이 같으면 그리지 않고 304
        ShareOgImageContent content = ShareOgImageContent.from(sharePreview.get());
        String entityTag = content.toEntityTag();
        if (webRequest.checkNotModified(entityTag)) {
            return null;
        }
        ShareOgImageProvider.ShareOgImage ogImage = shareOgImageProvider.renderArticleImage(content);
        if (ogImage.isFallback()) {
            return toPngResponse(HttpStatus.OK, FALLBACK_IMAGE_CACHE, ogImage.pngBytes());
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(ARTICLE_IMAGE_CACHE)
                .eTag(entityTag)
                .body(ogImage.pngBytes());
    }

    @GetMapping(SharePaths.DEFAULT_OG_IMAGE)
    public ResponseEntity<byte[]> getDefaultOgImage() {
        return toPngResponse(HttpStatus.OK, DEFAULT_IMAGE_CACHE, shareOgImageProvider.getDefaultImage());
    }

    private static ResponseEntity<byte[]> toPngResponse(HttpStatus status, CacheControl cacheControl, byte[] pngBytes) {
        return ResponseEntity.status(status)
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(cacheControl)
                .body(pngBytes);
    }
}
