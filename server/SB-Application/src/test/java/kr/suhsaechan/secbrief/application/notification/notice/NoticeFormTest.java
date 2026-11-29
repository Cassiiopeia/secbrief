package kr.suhsaechan.secbrief.application.notification.notice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeForm.ValidatedNotice;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.NoticeCallToActionKind;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 공지 입력 검증: 본문 줄바꿈 LF (#87), 버튼(종류·글자·앱 경로·웹 주소), 모달 설정(서울 시각·기간·우선순위·대상) (#130)
 */
class NoticeFormTest {

    @Test
    void normalizesCrLfAndCrLineBreaksToLf() {
        ValidatedNotice notice = form(" 점검 안내 ", "  첫 줄\r\n둘째 줄\r셋째 줄\n넷째 줄\r\n", "NONE", "", "").toValidated();

        assertThat(notice.title()).isEqualTo("점검 안내");
        assertThat(notice.body()).isEqualTo("첫 줄\n둘째 줄\n셋째 줄\n넷째 줄").doesNotContain("\r");
        assertThat(notice.callToAction()).isNull();
        assertThat(notice.linkUrl()).isNull();
    }

    @Test
    void keepsWebUrlButtonInLinkUrlAndAppRouteSeparately() {
        ValidatedNotice webNotice = form("안내", "본문", "WEB_URL", "", " https://example.com/a ").toValidated();
        assertThat(webNotice.linkUrl()).isEqualTo("https://example.com/a");
        assertThat(webNotice.appRoute()).isNull();
        assertThat(webNotice.callToAction().shownLabel()).isEqualTo(NoticeCallToAction.DEFAULT_LABEL);

        ValidatedNotice routeNotice = form("안내", "본문", "APP_ROUTE", "경보 보기", "/alert-level").toValidated();
        assertThat(routeNotice.callToAction().kind()).isEqualTo(NoticeCallToActionKind.APP_ROUTE);
        assertThat(routeNotice.appRoute()).isEqualTo("/alert-level");
        assertThat(routeNotice.linkUrl()).isNull();
        assertThat(routeNotice.callToActionLabel()).isEqualTo("경보 보기");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/news", "/articles/123", "/notices/7", "/notifications?segment=NOTICE",
            "/vulnerability?group=kev&today=1"})
    void allowsKnownAppRoutes(String route) {
        assertThat(NoticeAppRoutePolicy.isAllowedAppRoute(route)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "news", "//evil.example", "https://example.com", "/unknown", "/articles/abc",
            "/news?x=<script>", "/news?", "/articles/1/../../admin"})
    void rejectsUnknownAppRoutes(String route) {
        assertThat(NoticeAppRoutePolicy.isAllowedAppRoute(route)).isFalse();
        assertThatThrownBy(() -> form("안내", "본문", "APP_ROUTE", "", route).toValidated())
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOTICE_CTA_APP_ROUTE_INVALID);
    }

    @Test
    void rejectsInvalidButtonValues() {
        expectError(form("안내", "본문", "WEB_URL", "", "javascript:alert(1)"), ErrorCode.NOTICE_LINK_URL_INVALID);
        expectError(form("안내", "본문", "PHONE", "", "010"), ErrorCode.NOTICE_CTA_KIND_INVALID);
        expectError(form("안내", "본문", "WEB_URL", "가".repeat(21), "https://example.com"),
                ErrorCode.NOTICE_CTA_LABEL_LENGTH);
    }

    @Test
    void parsesSeoulDisplayWindowAndRejectsReversedWindow() {
        ValidatedNotice notice = modalForm("2026-12-01T09:00", "2026-12-08T09:00", "70", "IOS").toValidated();

        assertThat(notice.modalSchedule().isModalEnabled()).isTrue();
        assertThat(notice.modalSchedule().displayStartsAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
        assertThat(notice.modalSchedule().displayEndsAt()).isEqualTo(Instant.parse("2026-12-08T00:00:00Z"));
        assertThat(notice.modalSchedule().priority()).isEqualTo(70);
        assertThat(notice.modalSchedule().targetPlatform()).isEqualTo(NoticeTargetPlatform.IOS);
        assertThat(NoticeModalSchedule.toDateTimeInputText(notice.modalSchedule().displayStartsAt()))
                .isEqualTo("2026-12-01T09:00");

        expectError(modalForm("2026-12-08T09:00", "2026-12-08T09:00", "0", "ALL"), ErrorCode.NOTICE_DISPLAY_WINDOW_INVALID);
        expectError(modalForm("내일", "", "0", "ALL"), ErrorCode.NOTICE_DATE_TIME_INVALID);
        expectError(modalForm("", "", "101", "ALL"), ErrorCode.NOTICE_PRIORITY_RANGE);
        expectError(modalForm("", "", "높음", "ALL"), ErrorCode.NOTICE_PRIORITY_RANGE);
        expectError(modalForm("", "", "0", "WEB"), ErrorCode.NOTICE_TARGET_PLATFORM_INVALID);
    }

    @Test
    void emptyFormMeansNoButtonInboxOnlyAllPlatforms() {
        NoticeForm emptyForm = NoticeForm.empty();
        ValidatedNotice notice = new NoticeForm("제목", "본문", false, emptyForm.callToActionKind(), "", "", false, "", "",
                emptyForm.priority(), emptyForm.targetPlatform(), "", false, false).toValidated();

        assertThat(notice.callToAction()).isNull();
        assertThat(notice.modalSchedule().isModalEnabled()).isFalse();
        assertThat(notice.modalSchedule().priority()).isZero();
        assertThat(notice.modalSchedule().targetPlatform()).isEqualTo(NoticeTargetPlatform.ALL);
        assertThat(notice.imageAltText()).isNull();
    }

    private static void expectError(NoticeForm noticeForm, ErrorCode errorCode) {
        assertThatThrownBy(noticeForm::toValidated).isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }

    private static NoticeForm form(String title, String body, String kind, String label, String target) {
        return new NoticeForm(title, body, false, kind, label, target, false, "", "", "0", "ALL", "", false, false);
    }

    private static NoticeForm modalForm(String startsAt, String endsAt, String priority, String platform) {
        return new NoticeForm("안내", "본문", false, "NONE", "", "", true, startsAt, endsAt, priority, platform, "", false,
                false);
    }
}
