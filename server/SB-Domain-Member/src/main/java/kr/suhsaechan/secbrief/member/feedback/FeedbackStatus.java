package kr.suhsaechan.secbrief.member.feedback;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 제보 처리 상태 4개 (feedback_report.status 값 = 이름): 화면 이름, 관리자 배지 색 이름
 */
@Getter
@RequiredArgsConstructor
public enum FeedbackStatus {
    NEW("새로 옴", "warning"),
    IN_PROGRESS("확인 중", "info"),
    FIXED("고침", "success"),
    CLOSED("닫음", "ghost");

    private final String label;
    private final String tone;
}
