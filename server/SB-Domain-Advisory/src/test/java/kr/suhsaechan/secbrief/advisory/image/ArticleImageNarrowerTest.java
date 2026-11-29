package kr.suhsaechan.secbrief.advisory.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * 작은 폭 사본 (#134): 저장본 800x418 > 240 폭 비율 유지, 이미 좁으면 저장본 그대로, 깨진 바이트 거부
 */
class ArticleImageNarrowerTest {

    private static final Color FILL_COLOR = new Color(200, 30, 30);
    // JPEG 손실 압축 오차 허용 (채널당)
    private static final int COLOR_TOLERANCE = 12;

    private final ArticleImageNarrower narrower = new ArticleImageNarrower();

    @Test
    void narrowsToRequestedWidthKeepingRatio() throws IOException {
        BufferedImage narrowedImage = decode(narrower.toNarrowedJpeg(toJpeg(800, 418), 240));

        assertThat(narrowedImage.getWidth()).isEqualTo(240);
        assertThat(narrowedImage.getHeight()).isEqualTo(125);
        Color centerColor = new Color(narrowedImage.getRGB(120, 60));
        assertThat(Math.abs(centerColor.getRed() - FILL_COLOR.getRed())).isLessThanOrEqualTo(COLOR_TOLERANCE);
        assertThat(Math.abs(centerColor.getGreen() - FILL_COLOR.getGreen())).isLessThanOrEqualTo(COLOR_TOLERANCE);
    }

    @Test
    void keepsStoredBytesWhenAlreadyNarrowEnough() throws IOException {
        byte[] storedJpegBytes = toJpeg(200, 150);

        assertThat(narrower.toNarrowedJpeg(storedJpegBytes, 240)).isSameAs(storedJpegBytes);
    }

    @Test
    void rejectsBytesThatAreNotImage() {
        assertThatThrownBy(() -> narrower.toNarrowedJpeg(new byte[] {1, 2, 3}, 240))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    private static byte[] toJpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(FILL_COLOR);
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
