package kr.suhsaechan.secbrief.member.constant;

/**
 * 공지 모달 노출 상태 4개 (관리자 표 칩·필터 값): INBOX_ONLY 모달 꺼짐(알림함만), SCHEDULED 시작 전, SHOWING 노출 중, ENDED 끝남
 */
public enum NoticeDisplayStatus {
    INBOX_ONLY,
    SCHEDULED,
    SHOWING,
    ENDED
}
