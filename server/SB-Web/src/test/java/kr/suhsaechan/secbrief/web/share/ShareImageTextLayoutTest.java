package kr.suhsaechan.secbrief.web.share;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 그림 글 줄바꿈: 폭 안에 맞춤, 낱말 단위, 긴 낱말은 글자 단위, 줄 수를 넘으면 … 로 끝남
 */
class ShareImageTextLayoutTest {

    private static final ShareImageFonts SHARE_IMAGE_FONTS = new ShareImageFonts();
    private static final int MAX_WIDTH_PIXELS = 400;

    @Test
    void wrapsByWordsWithinWidth() {
        FontMetrics fontMetrics = toFontMetrics(40f);
        List<String> lines = ShareImageTextLayout.toLines("예시 VPN 인증 우회 취약점이 공개됐어요", fontMetrics, MAX_WIDTH_PIXELS, 3);

        assertThat(lines).hasSizeGreaterThan(1);
        assertThat(lines).allSatisfy(line -> assertThat(fontMetrics.stringWidth(line)).isLessThanOrEqualTo(MAX_WIDTH_PIXELS));
        assertThat(String.join(" ", lines)).isEqualTo("예시 VPN 인증 우회 취약점이 공개됐어요");
    }

    @Test
    void breaksLongWordByCharacters() {
        FontMetrics fontMetrics = toFontMetrics(40f);
        List<String> lines = ShareImageTextLayout.toLines("CVE-2026-12345678901234567890-ABCDEFGHIJ", fontMetrics, MAX_WIDTH_PIXELS, 3);

        assertThat(lines).hasSizeGreaterThan(1);
        assertThat(lines).allSatisfy(line -> assertThat(fontMetrics.stringWidth(line)).isLessThanOrEqualTo(MAX_WIDTH_PIXELS));
    }

    @Test
    void ellipsizesOverflowingLastLine() {
        FontMetrics fontMetrics = toFontMetrics(40f);
        List<String> lines = ShareImageTextLayout.toLines("가나다 라마바 사아자 차카타 파하 가나다 라마바 사아자 차카타 파하 가나다 라마바",
                fontMetrics, MAX_WIDTH_PIXELS, 2);

        assertThat(lines).hasSize(2);
        assertThat(lines.get(1)).endsWith("…");
        assertThat(fontMetrics.stringWidth(lines.get(1))).isLessThanOrEqualTo(MAX_WIDTH_PIXELS);
    }

    private static FontMetrics toFontMetrics(float sizePixels) {
        Font font = SHARE_IMAGE_FONTS.toBold(sizePixels);
        return new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics().getFontMetrics(font);
    }
}
