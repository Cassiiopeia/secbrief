package kr.suhsaechan.secbrief.web.share;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 링크 미리보기 그림 1200x630 PNG: 어두운 브랜드 바탕 > 앱 아이콘·이름 > 배지(분야·CVSS·악용 중) > 제목(2~3줄) > "앱에서 보기"
 * 색은 brand/brand-colors.json 어두운 값, 글꼴은 Pretendard (ShareImageFonts)
 */
@Component
public class ShareOgImageRenderer {

    // Open Graph 권장 크기 (카카오톡·페이스북 넓은 카드 1.91:1)
    public static final int IMAGE_WIDTH_PIXELS = 1200;
    public static final int IMAGE_HEIGHT_PIXELS = 630;
    private static final int PADDING_PIXELS = 72;
    private static final int CONTENT_WIDTH_PIXELS = IMAGE_WIDTH_PIXELS - PADDING_PIXELS * 2;
    // 머리: 아이콘 64 + 이름 32
    private static final int APP_ICON_SIZE_PIXELS = 64;
    private static final int APP_ICON_RADIUS_PIXELS = 16;
    // 아이콘 바탕이 그림 바탕과 같은 색이라 테두리로 구분
    private static final float APP_ICON_BORDER_PIXELS = 2f;
    private static final int HEADER_TOP_PIXELS = 60;
    private static final float APP_NAME_SIZE_PIXELS = 32f;
    private static final int APP_NAME_GAP_PIXELS = 20;
    // 배지
    private static final int BADGE_TOP_PIXELS = 176;
    private static final int BADGE_HEIGHT_PIXELS = 46;
    private static final int BADGE_HORIZONTAL_PADDING_PIXELS = 20;
    private static final int BADGE_GAP_PIXELS = 12;
    private static final float BADGE_TEXT_SIZE_PIXELS = 22f;
    // 제목: 2줄 안이면 큰 글자, 넘으면 작은 글자로 3줄까지
    private static final float TITLE_LARGE_SIZE_PIXELS = 66f;
    private static final float TITLE_SMALL_SIZE_PIXELS = 56f;
    private static final int TITLE_LARGE_MAX_LINES = 2;
    private static final int TITLE_SMALL_MAX_LINES = 3;
    private static final float TITLE_LINE_HEIGHT_RATIO = 1.28f;
    private static final int TITLE_GAP_AFTER_BADGES_PIXELS = 40;
    // 바닥: 앱에서 보기 알약 + 설명, 아래 띠
    private static final String CALL_TO_ACTION_LABEL = "앱에서 보기  →";
    private static final String TAGLINE = "보안 뉴스·취약점 알림";
    private static final int CALL_TO_ACTION_HEIGHT_PIXELS = 64;
    private static final int CALL_TO_ACTION_HORIZONTAL_PADDING_PIXELS = 32;
    // 알약 아래 ~ 띠 위 간격
    private static final int CALL_TO_ACTION_BOTTOM_GAP_PIXELS = 52;
    private static final float CALL_TO_ACTION_TEXT_SIZE_PIXELS = 27f;
    private static final float TAGLINE_SIZE_PIXELS = 24f;
    private static final int BOTTOM_STRIPE_HEIGHT_PIXELS = 10;
    // 오른쪽 위 장식 원 (feature 색, 반투명, 배지 줄 위에서 끝나게)
    private static final int DECORATION_DIAMETER_PIXELS = 520;
    private static final int DECORATION_CENTER_Y_PIXELS = -100;
    private static final float DECORATION_ALPHA = 0.32f;
    private static final float MUTED_TEXT_ALPHA = 0.62f;
    private static final String APP_NAME = "시큐브리프";
    private static final String KEV_BADGE_LABEL = "악용 중";
    // 빌드 때 mobile/assets/images/icon.png 에서 복사
    private static final String APP_ICON_RESOURCE = "static" + SharePaths.APP_ICON;
    private static final String PNG_FORMAT = "png";

    private final ShareImageFonts shareImageFonts;
    private final BufferedImage appIcon;
    private final Color backgroundColor;
    private final Color labelColor;
    private final Color mutedLabelColor;
    private final Color accentColor;
    private final Color onAccentColor;
    private final Color featureColor;
    private final Color onFeatureColor;
    private final Color surfaceRaisedColor;

    public ShareOgImageRenderer(ShareImageFonts shareImageFonts, SharePageBrandColors sharePageBrandColors) {
        this.shareImageFonts = shareImageFonts;
        this.appIcon = readAppIcon();
        this.backgroundColor = Color.decode(sharePageBrandColors.getDarkHex("background"));
        this.labelColor = Color.decode(sharePageBrandColors.getDarkHex("label"));
        this.mutedLabelColor = toTransparent(labelColor, MUTED_TEXT_ALPHA);
        this.accentColor = Color.decode(sharePageBrandColors.getDarkHex("accent"));
        this.onAccentColor = Color.decode(sharePageBrandColors.getDarkHex("onAccent"));
        this.featureColor = Color.decode(sharePageBrandColors.getDarkHex("feature"));
        this.onFeatureColor = Color.decode(sharePageBrandColors.getDarkHex("onFeature"));
        this.surfaceRaisedColor = Color.decode(sharePageBrandColors.getDarkHex("surfaceRaised"));
    }

    /** 그림 값 > PNG 바이트 */
    public byte[] render(ShareOgImageContent content) {
        BufferedImage image = new BufferedImage(IMAGE_WIDTH_PIXELS, IMAGE_HEIGHT_PIXELS, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            applyQualityHints(graphics);
            drawBackground(graphics);
            drawHeader(graphics);
            int titleTop = content.hasBadges()
                    ? drawBadges(graphics, content) + TITLE_GAP_AFTER_BADGES_PIXELS
                    : BADGE_TOP_PIXELS;
            drawTitle(graphics, content.title(), titleTop);
            drawFooter(graphics);
        } finally {
            graphics.dispose();
        }
        return toPng(image);
    }

    private void drawBackground(Graphics2D graphics) {
        graphics.setColor(backgroundColor);
        graphics.fillRect(0, 0, IMAGE_WIDTH_PIXELS, IMAGE_HEIGHT_PIXELS);
        // 오른쪽 위 장식 원 (머리 뒤, 제목과 겹쳐도 글이 읽히는 투명도)
        graphics.setColor(toTransparent(featureColor, DECORATION_ALPHA));
        int decorationLeft = IMAGE_WIDTH_PIXELS - DECORATION_DIAMETER_PIXELS / 2;
        graphics.fill(new Ellipse2D.Float(decorationLeft, DECORATION_CENTER_Y_PIXELS - DECORATION_DIAMETER_PIXELS / 2f,
                DECORATION_DIAMETER_PIXELS, DECORATION_DIAMETER_PIXELS));
        // 아래 띠: feature > accent
        graphics.setPaint(new GradientPaint(0, 0, featureColor, IMAGE_WIDTH_PIXELS, 0, accentColor));
        graphics.fillRect(0, IMAGE_HEIGHT_PIXELS - BOTTOM_STRIPE_HEIGHT_PIXELS, IMAGE_WIDTH_PIXELS, BOTTOM_STRIPE_HEIGHT_PIXELS);
    }

    private void drawHeader(Graphics2D graphics) {
        // 아이콘 (둥근 모서리로 자름 + 테두리)
        RoundRectangle2D.Float iconShape = new RoundRectangle2D.Float(PADDING_PIXELS, HEADER_TOP_PIXELS,
                APP_ICON_SIZE_PIXELS, APP_ICON_SIZE_PIXELS, APP_ICON_RADIUS_PIXELS * 2, APP_ICON_RADIUS_PIXELS * 2);
        Graphics2D iconGraphics = (Graphics2D) graphics.create();
        iconGraphics.setClip(iconShape);
        iconGraphics.drawImage(appIcon, PADDING_PIXELS, HEADER_TOP_PIXELS, APP_ICON_SIZE_PIXELS, APP_ICON_SIZE_PIXELS, null);
        iconGraphics.dispose();
        graphics.setColor(surfaceRaisedColor);
        graphics.setStroke(new BasicStroke(APP_ICON_BORDER_PIXELS));
        graphics.draw(iconShape);
        // 앱 이름 (아이콘 세로 가운데)
        Font appNameFont = shareImageFonts.toBold(APP_NAME_SIZE_PIXELS);
        graphics.setFont(appNameFont);
        graphics.setColor(labelColor);
        graphics.drawString(APP_NAME, PADDING_PIXELS + APP_ICON_SIZE_PIXELS + APP_NAME_GAP_PIXELS,
                toCenteredBaseline(graphics.getFontMetrics(), HEADER_TOP_PIXELS, APP_ICON_SIZE_PIXELS));
    }

    /** 배지 줄 (분야 > CVSS > 악용 중), 반환: 배지 아래 끝 y */
    private int drawBadges(Graphics2D graphics, ShareOgImageContent content) {
        List<Badge> badges = new ArrayList<>();
        if (content.topicLabel() != null) {
            badges.add(new Badge(content.topicLabel(), surfaceRaisedColor, labelColor));
        }
        if (content.cvssLabel() != null) {
            badges.add(new Badge(content.cvssLabel(), accentColor, onAccentColor));
        }
        if (content.isKev()) {
            badges.add(new Badge(KEV_BADGE_LABEL, featureColor, onFeatureColor));
        }
        graphics.setFont(shareImageFonts.toBold(BADGE_TEXT_SIZE_PIXELS));
        FontMetrics fontMetrics = graphics.getFontMetrics();
        int badgeLeft = PADDING_PIXELS;
        for (Badge badge : badges) {
            int badgeWidth = fontMetrics.stringWidth(badge.label()) + BADGE_HORIZONTAL_PADDING_PIXELS * 2;
            graphics.setColor(badge.backgroundColor());
            graphics.fill(new RoundRectangle2D.Float(badgeLeft, BADGE_TOP_PIXELS, badgeWidth, BADGE_HEIGHT_PIXELS,
                    BADGE_HEIGHT_PIXELS, BADGE_HEIGHT_PIXELS));
            graphics.setColor(badge.textColor());
            graphics.drawString(badge.label(), badgeLeft + BADGE_HORIZONTAL_PADDING_PIXELS,
                    toCenteredBaseline(fontMetrics, BADGE_TOP_PIXELS, BADGE_HEIGHT_PIXELS));
            badgeLeft += badgeWidth + BADGE_GAP_PIXELS;
        }
        return BADGE_TOP_PIXELS + BADGE_HEIGHT_PIXELS;
    }

    private void drawTitle(Graphics2D graphics, String title, int titleTop) {
        // 글자 크기 고르기: 큰 글자로 2줄 안이면 그대로, 아니면 작은 글자 3줄까지
        Font largeFont = shareImageFonts.toBold(TITLE_LARGE_SIZE_PIXELS);
        boolean isFittingLargeFont = ShareImageTextLayout.countLines(title, graphics.getFontMetrics(largeFont),
                CONTENT_WIDTH_PIXELS) <= TITLE_LARGE_MAX_LINES;
        Font titleFont = isFittingLargeFont ? largeFont : shareImageFonts.toBold(TITLE_SMALL_SIZE_PIXELS);
        int maxLines = isFittingLargeFont ? TITLE_LARGE_MAX_LINES : TITLE_SMALL_MAX_LINES;
        graphics.setFont(titleFont);
        graphics.setColor(labelColor);
        FontMetrics fontMetrics = graphics.getFontMetrics();
        int lineHeight = Math.round(titleFont.getSize2D() * TITLE_LINE_HEIGHT_RATIO);
        int baseline = titleTop + fontMetrics.getAscent();
        for (String line : ShareImageTextLayout.toLines(title, fontMetrics, CONTENT_WIDTH_PIXELS, maxLines)) {
            graphics.drawString(line, PADDING_PIXELS, baseline);
            baseline += lineHeight;
        }
    }

    private void drawFooter(Graphics2D graphics) {
        int callToActionTop = IMAGE_HEIGHT_PIXELS - BOTTOM_STRIPE_HEIGHT_PIXELS - CALL_TO_ACTION_BOTTOM_GAP_PIXELS
                - CALL_TO_ACTION_HEIGHT_PIXELS;
        // 앱에서 보기 알약
        graphics.setFont(shareImageFonts.toBold(CALL_TO_ACTION_TEXT_SIZE_PIXELS));
        FontMetrics callToActionMetrics = graphics.getFontMetrics();
        int callToActionWidth = callToActionMetrics.stringWidth(CALL_TO_ACTION_LABEL) + CALL_TO_ACTION_HORIZONTAL_PADDING_PIXELS * 2;
        graphics.setColor(accentColor);
        graphics.fill(new RoundRectangle2D.Float(PADDING_PIXELS, callToActionTop, callToActionWidth,
                CALL_TO_ACTION_HEIGHT_PIXELS, CALL_TO_ACTION_HEIGHT_PIXELS, CALL_TO_ACTION_HEIGHT_PIXELS));
        graphics.setColor(onAccentColor);
        graphics.drawString(CALL_TO_ACTION_LABEL, PADDING_PIXELS + CALL_TO_ACTION_HORIZONTAL_PADDING_PIXELS,
                toCenteredBaseline(callToActionMetrics, callToActionTop, CALL_TO_ACTION_HEIGHT_PIXELS));
        // 오른쪽 끝 설명
        graphics.setFont(shareImageFonts.toMedium(TAGLINE_SIZE_PIXELS));
        FontMetrics taglineMetrics = graphics.getFontMetrics();
        graphics.setColor(mutedLabelColor);
        graphics.drawString(TAGLINE, IMAGE_WIDTH_PIXELS - PADDING_PIXELS - taglineMetrics.stringWidth(TAGLINE),
                toCenteredBaseline(taglineMetrics, callToActionTop, CALL_TO_ACTION_HEIGHT_PIXELS));
    }

    // 상자 세로 가운데에 글을 놓는 기준선
    private static int toCenteredBaseline(FontMetrics fontMetrics, int boxTop, int boxHeight) {
        return boxTop + (boxHeight - fontMetrics.getAscent() - fontMetrics.getDescent()) / 2 + fontMetrics.getAscent();
    }

    private static void applyQualityHints(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setComposite(AlphaComposite.SrcOver);
    }

    private static Color toTransparent(Color color, float alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(alpha * 255));
    }

    private static BufferedImage readAppIcon() {
        try (InputStream inputStream = new ClassPathResource(APP_ICON_RESOURCE).getInputStream()) {
            return ImageIO.read(inputStream);
        } catch (IOException exception) {
            throw new UncheckedIOException("[share og image] app icon not found : " + APP_ICON_RESOURCE, exception);
        }
    }

    private static byte[] toPng(BufferedImage image) {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            ImageIO.write(image, PNG_FORMAT, outputStream);
            return outputStream.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private record Badge(String label, Color backgroundColor, Color textColor) {
    }
}
