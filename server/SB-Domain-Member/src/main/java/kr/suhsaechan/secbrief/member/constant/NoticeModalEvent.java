package kr.suhsaechan.secbrief.member.constant;

/**
 * 공지 모달 집계 사건 4개 (이름이 그대로 API 값): 보임, 닫기, 일주일간 보지 않기, 버튼 누름
 * 값 = 앱 NOTICE_MODAL_EVENTS (앱 server-contract.test 가 비교)
 */
public enum NoticeModalEvent {
    SHOWN,
    CLOSED,
    SNOOZED,
    CTA_TAPPED
}
