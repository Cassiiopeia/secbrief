package kr.suhsaechan.secbrief.member.constant;

/**
 * 공지 노출 상태 4개 (관리자 표 칩·필터 값): SCHEDULED 시작 전(앱 어디에도 안 보임), INBOX_ONLY 모달 꺼짐(알림함만), SHOWING 모달 노출 중, ENDED 모달 끝남
 */
public enum NoticeDisplayStatus {
    INBOX_ONLY,
    SCHEDULED,
    SHOWING,
    ENDED
}
