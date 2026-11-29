package kr.suhsaechan.secbrief.application.feedback;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import kr.suhsaechan.secbrief.common.text.TextTruncation;

/**
 * 제보 입력 검증·정리 규칙: 글, 이메일, 설치 id, 사진 수·크기·형식, 진단 JSON, 짧은 칸 정리
 * 짧은 칸(버전·모델·에러 코드·화면)은 거부하지 않고 제어문자 제거 + 길이 자르기 (재현 단서를 버리지 않게)
 */
public final class FeedbackSubmissionPolicy {

    public static final int MAXIMUM_MESSAGE_LENGTH = 2000;
    public static final int MAXIMUM_REPLY_EMAIL_LENGTH = 254;
    public static final int MAXIMUM_IMAGE_COUNT = 3;
    // 사진 1장 원본 최대 크기 (5MB): multipart 설정 spring.servlet.multipart.max-file-size 와 같게
    public static final int MAXIMUM_IMAGE_BYTES = 5 * 1024 * 1024;
    // 진단 JSON 최대 크기 (256KB, UTF-8 바이트): 앱 링버퍼 상한 합보다 넉넉히
    public static final int MAXIMUM_DIAGNOSTICS_BYTES = 256 * 1024;
    public static final int MAXIMUM_MEMO_LENGTH = 2000;
    // 짧은 칸 길이 (feedback_report 칸 크기와 같음)
    static final int MAXIMUM_VERSION_LENGTH = 32;
    static final int MAXIMUM_DEVICE_MODEL_LENGTH = 80;
    static final int MAXIMUM_ERROR_CODE_LENGTH = 64;
    static final int MAXIMUM_SCREEN_PATH_LENGTH = 200;
    // 플랫폼 값 3개: 앱 Platform.OS 대문자
    static final Set<String> PLATFORMS = Set.of("IOS", "ANDROID", "WEB");
    static final String UNKNOWN_VALUE = "unknown";

    // 설치 id: 앱이 만든 임의 값 (UUID 모양 포함 영숫자·-, 8~64자)
    private static final Pattern INSTALLATION_ID_PATTERN = Pattern.compile("[A-Za-z0-9-]{8,64}");
    // 이메일 모양 (@ 앞뒤 공백 없음, 도메인에 점 1개 이상): 엄격한 RFC 검사는 하지 않음
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    // 받는 사진 형식 3개 (앱이 JPEG 로 줄여 보냄, 웹은 PNG·WebP 가 올 수 있음)
    private static final List<String> ALLOWED_IMAGE_CONTENT_TYPES = List.of("image/jpeg", "image/png", "image/webp");
    // 제어문자 (줄바꿈·탭 포함): 짧은 칸에서 지움
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cntrl}");
    // 글 본문은 줄바꿈·탭을 살리고 그 밖의 제어문자만 지움
    private static final Pattern MESSAGE_CONTROL_CHARACTERS = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");

    private FeedbackSubmissionPolicy() {
    }

    /**
     * 글: CRLF > LF, 제어문자 제거, 앞뒤 공백 제거 > 1~2000자
     */
    public static String toValidMessage(String message) {
        String normalizedMessage = message == null ? "" : MESSAGE_CONTROL_CHARACTERS.matcher(
                message.replace("\r\n", "\n").replace('\r', '\n')).replaceAll("").strip();
        if (normalizedMessage.isEmpty() || normalizedMessage.length() > MAXIMUM_MESSAGE_LENGTH) {
            throw new CustomException(ErrorCode.FEEDBACK_MESSAGE_LENGTH);
        }
        return normalizedMessage;
    }

    /**
     * 회신 이메일: 비었으면 null, 있으면 254자 안 이메일 모양
     */
    public static String toValidReplyEmail(String replyEmail) {
        if (replyEmail == null || replyEmail.isBlank()) {
            return null;
        }
        String strippedEmail = replyEmail.strip();
        if (strippedEmail.length() > MAXIMUM_REPLY_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(strippedEmail).matches()) {
            throw new CustomException(ErrorCode.FEEDBACK_REPLY_EMAIL_INVALID);
        }
        return strippedEmail;
    }

    /**
     * 설치 id > SHA-256 16진수 (원문은 저장하지 않음)
     */
    public static String toInstallationIdHash(String installationId) {
        if (installationId == null || !INSTALLATION_ID_PATTERN.matcher(installationId).matches()) {
            throw new CustomException(ErrorCode.FEEDBACK_INSTALLATION_ID_INVALID);
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(installationId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            // 자바 표준 알고리즘이라 일어나지 않음
            throw new IllegalStateException(exception);
        }
    }

    /**
     * 사진 수 3장 이하, 장마다 5MB 이하 + 형식 3개 (디코드는 리사이저가 한 번 더 확인)
     */
    public static void requireValidImages(List<FeedbackImageUpload> imageUploads) {
        if (imageUploads.size() > MAXIMUM_IMAGE_COUNT) {
            throw new CustomException(ErrorCode.FEEDBACK_IMAGE_COUNT_EXCEEDED);
        }
        for (FeedbackImageUpload imageUpload : imageUploads) {
            if (imageUpload.originalBytes().length > MAXIMUM_IMAGE_BYTES) {
                throw new CustomException(ErrorCode.FEEDBACK_IMAGE_TOO_LARGE);
            }
            if (imageUpload.originalBytes().length == 0 || !isAllowedImageContentType(imageUpload.contentType())) {
                throw new CustomException(ErrorCode.FEEDBACK_IMAGE_INVALID);
            }
        }
    }

    /**
     * 진단: 없으면 null, 객체만 받음 > 가린 JSON 글자 (256KB 이하)
     */
    public static String toMaskedDiagnosticsJson(JsonNode diagnostics) {
        if (diagnostics == null || diagnostics.isNull() || diagnostics.isMissingNode()) {
            return null;
        }
        if (!diagnostics.isObject()) {
            throw new CustomException(ErrorCode.FEEDBACK_DIAGNOSTICS_INVALID);
        }
        String diagnosticsJson;
        try {
            diagnosticsJson = JsonSupport.OBJECT_MAPPER.writeValueAsString(diagnostics);
        } catch (JsonProcessingException exception) {
            throw new CustomException(ErrorCode.FEEDBACK_DIAGNOSTICS_INVALID);
        }
        if (diagnosticsJson.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_DIAGNOSTICS_BYTES) {
            throw new CustomException(ErrorCode.FEEDBACK_DIAGNOSTICS_TOO_LARGE);
        }
        return FeedbackSensitiveTextMasker.mask(diagnosticsJson);
    }

    /**
     * 플랫폼: 아는 값 3개만, 그 밖은 unknown
     */
    public static String toPlatform(String platform) {
        String upperPlatform = platform == null ? "" : platform.strip().toUpperCase(Locale.ROOT);
        return PLATFORMS.contains(upperPlatform) ? upperPlatform : UNKNOWN_VALUE;
    }

    /**
     * 앱 버전: 비었으면 unknown (필수 칸)
     */
    public static String toAppVersion(String appVersion) {
        String cleanedVersion = toCleanShortText(appVersion, MAXIMUM_VERSION_LENGTH);
        return cleanedVersion == null ? UNKNOWN_VALUE : cleanedVersion;
    }

    public static String toVersionText(String versionText) {
        return toCleanShortText(versionText, MAXIMUM_VERSION_LENGTH);
    }

    public static String toDeviceModel(String deviceModel) {
        return toCleanShortText(deviceModel, MAXIMUM_DEVICE_MODEL_LENGTH);
    }

    public static String toErrorCode(String errorCode) {
        return toCleanShortText(errorCode, MAXIMUM_ERROR_CODE_LENGTH);
    }

    // 화면 경로는 쿼리를 빼고 저장 (검색어 등이 실릴 수 있음)
    public static String toScreenPath(String screenPath) {
        String cleanedPath = toCleanShortText(screenPath, MAXIMUM_SCREEN_PATH_LENGTH);
        if (cleanedPath == null) {
            return null;
        }
        int queryIndex = cleanedPath.indexOf('?');
        return queryIndex < 0 ? cleanedPath : cleanedPath.substring(0, queryIndex);
    }

    /**
     * 관리자 메모: 비었으면 null, 2000자 이하
     */
    public static String toValidMemo(String memo) {
        if (memo == null || memo.isBlank()) {
            return null;
        }
        String normalizedMemo = memo.replace("\r\n", "\n").strip();
        if (normalizedMemo.length() > MAXIMUM_MEMO_LENGTH) {
            throw new CustomException(ErrorCode.FEEDBACK_MEMO_LENGTH);
        }
        return normalizedMemo;
    }

    // 제어문자 제거 + 앞뒤 공백 제거 + 길이 자르기, 비면 null
    private static String toCleanShortText(String text, int maximumLength) {
        if (text == null) {
            return null;
        }
        String cleanedText = CONTROL_CHARACTERS.matcher(text).replaceAll("").strip();
        return cleanedText.isEmpty() ? null : TextTruncation.truncateKeepingSurrogatePairs(cleanedText, maximumLength);
    }

    // 형식 이름만 봄 (image/jpeg; charset=... 같은 매개변수는 뺌)
    private static boolean isAllowedImageContentType(String contentType) {
        if (contentType == null) {
            return false;
        }
        String mediaType = contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        return ALLOWED_IMAGE_CONTENT_TYPES.contains(mediaType);
    }
}
