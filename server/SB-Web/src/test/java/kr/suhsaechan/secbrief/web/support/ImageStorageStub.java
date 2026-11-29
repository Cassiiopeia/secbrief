package kr.suhsaechan.secbrief.web.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageStorage;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;

/**
 * 가짜 이미지 저장소 (@MockitoBean ArticleImageStorage 에 메모리 동작을 붙임): 저장·읽기·지우기, 지우기 실패 켜기
 */
public final class ImageStorageStub {

    private final Map<String, byte[]> bytesByObjectKey = new ConcurrentHashMap<>();
    private volatile boolean isDeleteFailing;

    private ImageStorageStub() {
    }

    public static ImageStorageStub install(ArticleImageStorage imageStorageMock) {
        ImageStorageStub stub = new ImageStorageStub();
        given(imageStorageMock.isAvailable()).willReturn(true);
        willAnswer(invocation -> stub.bytesByObjectKey.put(invocation.getArgument(0), invocation.getArgument(1)))
                .given(imageStorageMock).store(anyString(), any());
        given(imageStorageMock.read(anyString()))
                .willAnswer(invocation -> Optional.ofNullable(stub.bytesByObjectKey.get(invocation.<String>getArgument(0))));
        willAnswer(invocation -> {
            if (stub.isDeleteFailing) {
                throw new CustomException(ErrorCode.IMAGE_STORAGE_ERROR, "delete failed : AccessDenied");
            }
            return stub.bytesByObjectKey.remove(invocation.<String>getArgument(0));
        }).given(imageStorageMock).delete(anyString());
        return stub;
    }

    public Map<String, byte[]> storedBytesByObjectKey() {
        return bytesByObjectKey;
    }

    public void setDeleteFailing(boolean isDeleteFailing) {
        this.isDeleteFailing = isDeleteFailing;
    }

    // 시험용 PNG (단색)
    public static byte[] toPngBytes(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream pngBytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", pngBytes);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return pngBytes.toByteArray();
    }
}
