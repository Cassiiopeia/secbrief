package kr.suhsaechan.secbrief.web.share;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

@Component
class WeeklySecurityReportImage {
    private static final int WIDTH = ShareOgImageRenderer.IMAGE_WIDTH_PIXELS;
    private static final int HEIGHT = ShareOgImageRenderer.IMAGE_HEIGHT_PIXELS;
    private static final int MAX_ROWS = 5;
    private static final int LEFT = 64;
    private static final int ROW_WIDTH = WIDTH - 2 * LEFT;
    private static final String LAYOUT_VERSION = "1";

    private final ShareImageFonts fonts;
    private final BufferedImage background;
    private final Color foreground;
    private final Color accent;

    WeeklySecurityReportImage(ShareImageFonts fonts, SharePageBrandColors colors) {
        this.fonts = fonts;
        this.background = loadBackground();
        this.foreground = Color.decode(colors.getLightHex("label"));
        this.accent = Color.decode(colors.getLightHex("feature"));
    }

    String entityTag(WeeklySecurityReportController.Report report) {
        String fingerprint = LAYOUT_VERSION + report.weekStart() + report.weekEnd() + report.entries();
        return "\"" + DigestUtils.md5DigestAsHex(fingerprint.getBytes(StandardCharsets.UTF_8)) + "\"";
    }

    byte[] render(WeeklySecurityReportController.Report report) {
        BufferedImage canvas = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            if (background != null) {
                // 정사각 배경 비율을 유지하고 위쪽 리본을 사용해요.
                graphics.drawImage(background, 0, 0, WIDTH, WIDTH, null);
            }
            graphics.setFont(fonts.toBold(44));
            graphics.setColor(foreground);
            graphics.drawString("주간 보안 리포트", LEFT, 81);
            graphics.setFont(fonts.toMedium(22));
            graphics.drawString(report.weekStart() + " ~ " + report.weekEnd(), LEFT, 121);
            List<WeeklySecurityReportQuery.Entry> entries = report.entries();
            if (entries.isEmpty()) {
                graphics.drawString("이 주에 모은 취약점 소식이 없어요.", LEFT, 202);
            }
            for (int index = 0; index < Math.min(entries.size(), MAX_ROWS); index++) {
                drawRow(graphics, entries.get(index), 151 + index * 78);
            }
            graphics.setFont(fonts.toBold(23));
            graphics.setColor(foreground);
            graphics.drawString("시큐브리프 · 항목별 원문은 공유 링크에서 확인해요", LEFT, 593);
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(canvas, "png", output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void drawRow(Graphics2D graphics, WeeklySecurityReportQuery.Entry entry, int top) {
        graphics.setColor(Color.WHITE);
        graphics.fillRoundRect(LEFT, top, ROW_WIDTH, 66, 18, 18);
        graphics.setColor(accent);
        graphics.setFont(fonts.toBold(21));
        graphics.drawString(entry.kev() ? "KEV 등재" : "긴급", LEFT + 20, top + 42);
        graphics.setColor(foreground);
        graphics.setFont(fonts.toBold(27));
        String title = entry.cveId() == null || entry.title().contains(entry.cveId())
                ? entry.title() : entry.cveId() + " · " + entry.title();
        String line = ShareImageTextLayout.toLines(title, graphics.getFontMetrics(), ROW_WIDTH - 170, 1)
                .stream().findFirst().orElse("");
        graphics.drawString(line, LEFT + 141, top + 43);
    }

    private static BufferedImage loadBackground() {
        try (InputStream input = new ClassPathResource("share/weekly-background.png").getInputStream()) {
            return ImageIO.read(input);
        } catch (IOException exception) {
            return null;
        }
    }
}
