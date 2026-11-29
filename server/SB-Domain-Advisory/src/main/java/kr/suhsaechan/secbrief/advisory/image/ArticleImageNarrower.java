package kr.suhsaechan.secbrief.advisory.image;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.springframework.stereotype.Component;

/**
 * 저장본 JPEG > 작은 폭 사본 (목록·카드용, #134): 디코드 > 폭 기준 비율 유지 축소 > JPEG 인코딩
 * 입력은 ArticleImageResizer 가 만든 저장본(긴 변 800px 이하 RGB JPEG)이라 형식·크기 검사는 하지 않음
 */
@Component
public class ArticleImageNarrower {

    // 저장본과 같은 화질 (ArticleImageResizer 와 같은 값)
    private static final float JPEG_QUALITY = 0.82f;
    private static final String JPEG_FORMAT_NAME = "jpeg";

    /**
     * 저장본 > 폭 maximumWidthPixels 이하 JPEG (이미 그 폭 이하면 다시 인코딩하지 않고 저장본 그대로)
     */
    public byte[] toNarrowedJpeg(byte[] storedJpegBytes, int maximumWidthPixels) {
        BufferedImage storedImage = decode(storedJpegBytes);
        if (storedImage.getWidth() <= maximumWidthPixels) {
            return storedJpegBytes;
        }
        return encodeJpeg(drawNarrowed(storedImage, maximumWidthPixels));
    }

    // 깨진 파일은 리더가 여러 종류의 예외를 던짐, 읽을 리더가 없으면 null
    private static BufferedImage decode(byte[] storedJpegBytes) {
        BufferedImage storedImage;
        try {
            storedImage = ImageIO.read(new ByteArrayInputStream(storedJpegBytes));
        } catch (IOException | RuntimeException exception) {
            throw rejected("decode failed : " + exception.getClass().getSimpleName());
        }
        if (storedImage == null) {
            throw rejected("decode failed : unsupported image");
        }
        return storedImage;
    }

    private static BufferedImage drawNarrowed(BufferedImage storedImage, int targetWidth) {
        int targetHeight = Math.max(1, (int) Math.round((double) storedImage.getHeight() * targetWidth / storedImage.getWidth()));
        BufferedImage targetImage = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = targetImage.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(storedImage, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        return targetImage;
    }

    private static byte[] encodeJpeg(BufferedImage image) {
        ImageWriter jpegWriter = ImageIO.getImageWritersByFormatName(JPEG_FORMAT_NAME).next();
        ByteArrayOutputStream jpegBytes = new ByteArrayOutputStream();
        try (ImageOutputStream imageOutputStream = new MemoryCacheImageOutputStream(jpegBytes)) {
            ImageWriteParam writeParam = jpegWriter.getDefaultWriteParam();
            writeParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            writeParam.setCompressionQuality(JPEG_QUALITY);
            jpegWriter.setOutput(imageOutputStream);
            jpegWriter.write(null, new IIOImage(image, null, null), writeParam);
        } catch (IOException exception) {
            throw rejected("encode failed : " + exception.getClass().getSimpleName());
        } finally {
            jpegWriter.dispose();
        }
        return jpegBytes.toByteArray();
    }

    // 실패 공통: EXTERNAL_API_ERROR (ArticleImageResizer 와 같은 코드)
    private static CustomException rejected(String detail) {
        return new CustomException(ErrorCode.EXTERNAL_API_ERROR, detail);
    }
}
