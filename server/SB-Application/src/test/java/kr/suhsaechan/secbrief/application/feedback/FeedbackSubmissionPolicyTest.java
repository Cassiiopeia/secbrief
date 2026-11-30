package kr.suhsaechan.secbrief.application.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import org.junit.jupiter.api.Test;

/**
 * 제보 입력 규칙: 글·이메일·설치 id·사진·진단 검증, 서버 쪽 가리기, 짧은 칸 정리
 */
class FeedbackSubmissionPolicyTest {

    @Test
    void normalizesMessageAndRejectsEmptyOrTooLong() {
        assertThat(FeedbackSubmissionPolicy.toValidMessage("  첫 줄\r\n둘째 줄\u0007 ")).isEqualTo("첫 줄\n둘째 줄");
        assertRejected(() -> FeedbackSubmissionPolicy.toValidMessage("   "), ErrorCode.FEEDBACK_MESSAGE_LENGTH);
        assertRejected(() -> FeedbackSubmissionPolicy.toValidMessage("가".repeat(2001)), ErrorCode.FEEDBACK_MESSAGE_LENGTH);
        assertThat(FeedbackSubmissionPolicy.toValidMessage("가".repeat(2000))).hasSize(2000);
    }

    @Test
    void acceptsOptionalReplyEmailOnlyInEmailShape() {
        assertThat(FeedbackSubmissionPolicy.toValidReplyEmail(" ")).isNull();
        assertThat(FeedbackSubmissionPolicy.toValidReplyEmail(" user@example.com ")).isEqualTo("user@example.com");
        assertRejected(() -> FeedbackSubmissionPolicy.toValidReplyEmail("user@example"), ErrorCode.FEEDBACK_REPLY_EMAIL_INVALID);
        assertRejected(() -> FeedbackSubmissionPolicy.toValidReplyEmail("a b@example.com"), ErrorCode.FEEDBACK_REPLY_EMAIL_INVALID);
    }

    @Test
    void hashesInstallationIdAndRejectsOddShape() {
        String hash = FeedbackSubmissionPolicy.toInstallationIdHash("3f2b8c1e-1111-4222-8333-944455556666");
        assertThat(hash).hasSize(64).matches("[0-9a-f]+")
                .isEqualTo(FeedbackSubmissionPolicy.toInstallationIdHash("3f2b8c1e-1111-4222-8333-944455556666"));
        assertRejected(() -> FeedbackSubmissionPolicy.toInstallationIdHash("short"), ErrorCode.FEEDBACK_INSTALLATION_ID_INVALID);
        assertRejected(() -> FeedbackSubmissionPolicy.toInstallationIdHash("id with space!"), ErrorCode.FEEDBACK_INSTALLATION_ID_INVALID);
        assertRejected(() -> FeedbackSubmissionPolicy.toInstallationIdHash(null), ErrorCode.FEEDBACK_INSTALLATION_ID_INVALID);
    }

    @Test
    void limitsImageCountSizeAndType() {
        FeedbackImageUpload jpeg = new FeedbackImageUpload("image/jpeg", new byte[10]);
        FeedbackSubmissionPolicy.requireValidImages(List.of(jpeg, jpeg, jpeg));
        assertRejected(() -> FeedbackSubmissionPolicy.requireValidImages(List.of(jpeg, jpeg, jpeg, jpeg)),
                ErrorCode.FEEDBACK_IMAGE_COUNT_EXCEEDED);
        assertRejected(() -> FeedbackSubmissionPolicy.requireValidImages(List.of(
                new FeedbackImageUpload("image/png", new byte[FeedbackSubmissionPolicy.MAXIMUM_IMAGE_BYTES + 1]))),
                ErrorCode.FEEDBACK_IMAGE_TOO_LARGE);
        assertRejected(() -> FeedbackSubmissionPolicy.requireValidImages(List.of(new FeedbackImageUpload("image/gif", new byte[10]))),
                ErrorCode.FEEDBACK_IMAGE_INVALID);
        assertRejected(() -> FeedbackSubmissionPolicy.requireValidImages(List.of(new FeedbackImageUpload("image/jpeg", new byte[0]))),
                ErrorCode.FEEDBACK_IMAGE_INVALID);
        FeedbackSubmissionPolicy.requireValidImages(List.of(new FeedbackImageUpload("image/webp; q=1", new byte[10])));
    }

    @Test
    void masksDiagnosticsAgainAndLimitsSize() {
        ObjectNode diagnostics = JsonSupport.OBJECT_MAPPER.createObjectNode();
        diagnostics.putArray("logs").addObject()
                .put("message", "token ExponentPushToken[abcDEF123] mail me@example.com auth Bearer eyJhbGciOi.x-y");
        String maskedJson = FeedbackSubmissionPolicy.toMaskedDiagnosticsJson(diagnostics);
        assertThat(maskedJson).contains(FeedbackSensitiveTextMasker.MASKED_PUSH_TOKEN, FeedbackSensitiveTextMasker.MASKED_EMAIL,
                FeedbackSensitiveTextMasker.MASKED_BEARER).doesNotContain("abcDEF123", "me@example.com", "eyJhbGciOi");
        // 가린 뒤에도 JSON 으로 읽힘
        assertThat(JsonSupport.OBJECT_MAPPER.valueToTree(maskedJson).isTextual()).isTrue();

        assertThat(FeedbackSubmissionPolicy.toMaskedDiagnosticsJson(null)).isNull();
        JsonNode arrayDiagnostics = JsonSupport.OBJECT_MAPPER.createArrayNode();
        assertRejected(() -> FeedbackSubmissionPolicy.toMaskedDiagnosticsJson(arrayDiagnostics), ErrorCode.FEEDBACK_DIAGNOSTICS_INVALID);
        ObjectNode largeDiagnostics = JsonSupport.OBJECT_MAPPER.createObjectNode()
                .put("logs", "x".repeat(FeedbackSubmissionPolicy.MAXIMUM_DIAGNOSTICS_BYTES));
        assertRejected(() -> FeedbackSubmissionPolicy.toMaskedDiagnosticsJson(largeDiagnostics), ErrorCode.FEEDBACK_DIAGNOSTICS_TOO_LARGE);
    }

    @Test
    void cleansShortFieldsWithoutRejecting() {
        assertThat(FeedbackSubmissionPolicy.toPlatform("ios")).isEqualTo("IOS");
        assertThat(FeedbackSubmissionPolicy.toPlatform("windows")).isEqualTo("unknown");
        assertThat(FeedbackSubmissionPolicy.toAppVersion(null)).isEqualTo("unknown");
        assertThat(FeedbackSubmissionPolicy.toAppVersion("0.10.1\n")).isEqualTo("0.10.1");
        assertThat(FeedbackSubmissionPolicy.toDeviceModel("m".repeat(100))).hasSize(80);
        assertThat(FeedbackSubmissionPolicy.toErrorCode("  ")).isNull();
        // 화면 경로의 쿼리(검색어 등)는 뺌
        assertThat(FeedbackSubmissionPolicy.toScreenPath("/search?q=fortinet")).isEqualTo("/search");
        assertThat(FeedbackSubmissionPolicy.toValidMemo(" 재현함\r\n0.10.2 에서 고침 ")).isEqualTo("재현함\n0.10.2 에서 고침");
        assertRejected(() -> FeedbackSubmissionPolicy.toValidMemo("m".repeat(2001)), ErrorCode.FEEDBACK_MEMO_LENGTH);
    }

    private static void assertRejected(Runnable action, ErrorCode expectedErrorCode) {
        assertThatThrownBy(action::run).isInstanceOf(CustomException.class)
                .satisfies(exception -> assertThat(((CustomException) exception).getErrorCode()).isEqualTo(expectedErrorCode));
    }
}
