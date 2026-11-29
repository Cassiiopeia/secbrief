package kr.suhsaechan.secbrief.web.share;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 링크 미리보기 그림 글꼴: Pretendard 굵게·중간 (앱과 같은 글꼴, 서버 이미지에 한글 글꼴이 없어 jar 에 담음)
 * 원본은 mobile/assets/fonts, SB-Web build.gradle processResources 가 classpath share/fonts/ 로 복사
 */
@Component
public class ShareImageFonts {

    static final String BOLD_FONT_RESOURCE = "share/fonts/Pretendard-Bold.ttf";
    static final String MEDIUM_FONT_RESOURCE = "share/fonts/Pretendard-Medium.ttf";

    private final Font boldFont;
    private final Font mediumFont;

    public ShareImageFonts() {
        this.boldFont = readFont(BOLD_FONT_RESOURCE);
        this.mediumFont = readFont(MEDIUM_FONT_RESOURCE);
    }

    public Font toBold(float sizePixels) {
        return boldFont.deriveFont(sizePixels);
    }

    public Font toMedium(float sizePixels) {
        return mediumFont.deriveFont(sizePixels);
    }

    private static Font readFont(String resource) {
        try (InputStream inputStream = new ClassPathResource(resource).getInputStream()) {
            return Font.createFont(Font.TRUETYPE_FONT, inputStream);
        } catch (IOException | FontFormatException exception) {
            throw new IllegalStateException("[share og image] font not found : " + resource, exception);
        }
    }
}
