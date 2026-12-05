package kr.suhsaechan.secbrief.application.admin.usage;

/**
 * 일별 집계 종류 7개: 앱 화면 요청, 이미지, 공유 링크, 알림 누름, 푸시 발송 결과, 리텐션 이벤트, 계정 (#127)
 * 대시보드 "오늘 앱 요청"·이용 추이 그래프는 SCREEN_VIEW 만 셈
 */
public enum ApiUsageKind {
    SCREEN_VIEW,
    IMAGE,
    SHARE_LINK,
    NOTIFICATION_OPEN,
    PUSH_DELIVERY,
    RETENTION,
    ACCOUNT
}
