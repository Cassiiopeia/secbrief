package kr.suhsaechan.secbrief.member.constant;

/**
 * 공지 모달 집계 사건 4개 (이름이 그대로 API 값): 보임, 닫기, 일주일간 보지 않기, 버튼 누름
 * 앱 noticeModalEvents 와 함께 바꿈 (server-contract.test)
 */
public enum NoticeModalEvent {
    SHOWN,
    CLOSED,
    SNOOZED,
    CTA_TAPPED
}
