package kr.suhsaechan.secbrief.application.notification.notice;

import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;

/**
 * 관리자 공지 입력 (쓴 그대로, 틀려도 화면에 다시 채움): 글(제목·본문·고정), 버튼(종류·글자·대상), 모달(켜기·기간·우선순위·대상),
 * 이미지 설명, 고칠 때만 쓰는 2개(다시 보여 주기, 이미지 빼기)
 * 시각 칸은 서울 datetime-local 글자, 버튼 종류는 NONE·APP_ROUTE·WEB_URL
 */
public record NoticeForm(String title, String body, Boolean isPinned,
                         String callToActionKind, String callToActionLabel, String callToActionTarget,
                         Boolean isModalEnabled, String displayStartsAt, String displayEndsAt, String priority,
                         String targetPlatform, String imageAltText, Boolean shouldShowAgain, Boolean shouldRemoveImage) {

    // 체크 상자 4개는 끄면 값이 오지 않음 (폼 바인딩이 null 로 줌) > false
    public NoticeForm {
        isPinned = Boolean.TRUE.equals(isPinned);
        isModalEnabled = Boolean.TRUE.equals(isModalEnabled);
        shouldShowAgain = Boolean.TRUE.equals(shouldShowAgain);
        shouldRemoveImage = Boolean.TRUE.equals(shouldRemoveImage);
    }

    public static final int MAXIMUM_TITLE_LENGTH = 100;
    public static final int MAXIMUM_BODY_LENGTH = 5000;
    public static final int MAXIMUM_IMAGE_ALT_TEXT_LENGTH = 200;
    // 브라우저 textarea 가 보내는 CRLF·CR 줄바꿈 (앱이 줄마다 \r 을 그리지 않게 LF 로, #87)
    private static final Pattern CARRIAGE_RETURN_LINE_BREAK = Pattern.compile("\r\n?");
    private static final String LINE_FEED = "\n";

    // 새 공지 쓰기 빈 칸: 버튼 없음, 모달 꺼짐, 우선순위 0, 전체 대상
    public static NoticeForm empty() {
        return new NoticeForm("", "", false, NoticeCallToAction.NONE_KIND_NAME, "", "", false, "", "", "0", "ALL", "",
                false, false);
    }

    /**
     * 정리 + 검증: 앞뒤 공백·본문 줄바꿈 LF > 길이(제목 1~100, 본문 1~5000, 이미지 설명 200) > 버튼 > 모달 설정
     */
    public ValidatedNotice toValidated() {
        String trimmedTitle = title == null ? "" : title.strip();
        String trimmedBody = body == null ? "" : CARRIAGE_RETURN_LINE_BREAK.matcher(body).replaceAll(LINE_FEED).strip();
        String trimmedImageAltText = imageAltText == null || imageAltText.isBlank() ? null : imageAltText.strip();
        if (trimmedTitle.isEmpty() || trimmedTitle.length() > MAXIMUM_TITLE_LENGTH) {
            throw new CustomException(ErrorCode.NOTICE_TITLE_LENGTH);
        }
        if (trimmedBody.isEmpty() || trimmedBody.length() > MAXIMUM_BODY_LENGTH) {
            throw new CustomException(ErrorCode.NOTICE_BODY_LENGTH);
        }
        if (trimmedImageAltText != null && trimmedImageAltText.length() > MAXIMUM_IMAGE_ALT_TEXT_LENGTH) {
            throw new CustomException(ErrorCode.NOTICE_IMAGE_ALT_TEXT_LENGTH);
        }
        return new ValidatedNotice(trimmedTitle, trimmedBody, isPinned,
                NoticeCallToAction.fromForm(callToActionKind, callToActionLabel, callToActionTarget),
                NoticeModalSchedule.fromForm(isModalEnabled, displayStartsAt, displayEndsAt, priority, targetPlatform),
                trimmedImageAltText);
    }

    /**
     * 검증한 공지: 버튼은 없으면 null
     */
    public record ValidatedNotice(String title, String body, boolean isPinned, NoticeCallToAction callToAction,
                                  NoticeModalSchedule modalSchedule, String imageAltText) {

        public String linkUrl() {
            return callToAction == null ? null : callToAction.linkUrl();
        }

        public String appRoute() {
            return callToAction == null ? null : callToAction.appRoute();
        }

        public String callToActionLabel() {
            return callToAction == null ? null : callToAction.label();
        }
    }
}
