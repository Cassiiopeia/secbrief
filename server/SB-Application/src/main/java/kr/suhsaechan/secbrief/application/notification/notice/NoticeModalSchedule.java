package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;

/**
 * 공지 모달 설정 (검증한 값): 켜기, 노출 기간 [시작, 끝) (없으면 바로·계속), 우선순위 0~100, 대상 플랫폼
 * 관리자 화면 시각 칸은 서울 시각 (datetime-local, 예: 2026-11-29T09:00)
 */
public record NoticeModalSchedule(boolean isModalEnabled, Instant displayStartsAt, Instant displayEndsAt, int priority,
                                  NoticeTargetPlatform targetPlatform) {

    public static final int MINIMUM_PRIORITY = 0;
    public static final int MAXIMUM_PRIORITY = 100;
    // datetime-local 값 모양 (초는 받지 않음)
    private static final DateTimeFormatter DATE_TIME_INPUT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    /**
     * 관리자 입력 > 모달 설정: 시각 해석(서울) > 끝 > 시작 > 우선순위 범위 > 대상
     */
    public static NoticeModalSchedule fromForm(boolean isModalEnabled, String startsAtText, String endsAtText,
                                               String priorityText, String targetPlatformName) {
        Instant displayStartsAt = toInstant(startsAtText);
        Instant displayEndsAt = toInstant(endsAtText);
        if (displayStartsAt != null && displayEndsAt != null && !displayEndsAt.isAfter(displayStartsAt)) {
            throw new CustomException(ErrorCode.NOTICE_DISPLAY_WINDOW_INVALID);
        }
        return new NoticeModalSchedule(isModalEnabled, displayStartsAt, displayEndsAt, toPriority(priorityText),
                toTargetPlatform(targetPlatformName));
    }

    /**
     * 시각 > 관리자 시각 칸 값 (서울, 없으면 빈 글자)
     */
    public static String toDateTimeInputText(Instant instant) {
        return instant == null ? "" : DATE_TIME_INPUT_FORMATTER.format(instant.atZone(SeoulCalendar.SEOUL));
    }

    private static Instant toInstant(String dateTimeText) {
        if (dateTimeText == null || dateTimeText.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateTimeText.strip(), DATE_TIME_INPUT_FORMATTER).atZone(SeoulCalendar.SEOUL).toInstant();
        } catch (DateTimeParseException exception) {
            throw new CustomException(ErrorCode.NOTICE_DATE_TIME_INVALID);
        }
    }

    // 비우면 0
    private static int toPriority(String priorityText) {
        if (priorityText == null || priorityText.isBlank()) {
            return MINIMUM_PRIORITY;
        }
        try {
            int priority = Integer.parseInt(priorityText.strip());
            if (priority < MINIMUM_PRIORITY || priority > MAXIMUM_PRIORITY) {
                throw new CustomException(ErrorCode.NOTICE_PRIORITY_RANGE);
            }
            return priority;
        } catch (NumberFormatException exception) {
            throw new CustomException(ErrorCode.NOTICE_PRIORITY_RANGE);
        }
    }

    // 비우면 전체
    private static NoticeTargetPlatform toTargetPlatform(String targetPlatformName) {
        if (targetPlatformName == null || targetPlatformName.isBlank()) {
            return NoticeTargetPlatform.ALL;
        }
        try {
            return NoticeTargetPlatform.valueOf(targetPlatformName.strip());
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.NOTICE_TARGET_PLATFORM_INVALID);
        }
    }
}
