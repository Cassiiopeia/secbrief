package kr.suhsaechan.secbrief.web.share;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 링크 미리보기 그림 공급: 기사 그림 > 그리기 실패면 기본 그림 > 기본 그림도 실패면 앱 아이콘 (항상 PNG 를 돌려줌)
 * 기본 그림은 처음 한 번만 그려 둠
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShareOgImageProvider {

    private static final String APP_ICON_RESOURCE = "static" + SharePaths.APP_ICON;

    private final ShareOgImageRenderer shareOgImageRenderer;
    private volatile byte[] cachedDefaultImage;

    /** 기사 그림 (실패하면 기본 그림, 결과에 대체 여부 포함) */
    public ShareOgImage renderArticleImage(ShareOgImageContent content) {
        try {
            return new ShareOgImage(shareOgImageRenderer.render(content), false);
        } catch (RuntimeException exception) {
            log.warn("[share og image] failed : {}", exception.toString());
            return new ShareOgImage(getDefaultImage(), true);
        }
    }

    /** 기사 없는 그림 (실패하면 앱 아이콘) */
    public byte[] getDefaultImage() {
        byte[] defaultImage = cachedDefaultImage;
        if (defaultImage == null) {
            defaultImage = renderDefaultImageOrAppIcon();
            cachedDefaultImage = defaultImage;
        }
        return defaultImage;
    }

    private byte[] renderDefaultImageOrAppIcon() {
        try {
            return shareOgImageRenderer.render(ShareOgImageContent.defaultContent());
        } catch (RuntimeException exception) {
            log.warn("[share og image] default failed, using app icon : {}", exception.toString());
            return readAppIcon();
        }
    }

    private static byte[] readAppIcon() {
        try (InputStream inputStream = new ClassPathResource(APP_ICON_RESOURCE).getInputStream()) {
            return inputStream.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** PNG 바이트 + 기본 그림으로 대체했는지 */
    public record ShareOgImage(byte[] pngBytes, boolean isFallback) {
    }
}
