package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Instant;

/**
 * 앱 실행 시 모달 공지 1건: 번호, 내용 판(보지 않기 기록 기준), 제목, 본문 전체(줄바꿈 그대로), 이미지·버튼(없으면 null), 노출 끝 시각
 */
public record NoticeModalResponse(Long id, int contentVersion, String title, String body, NoticeImageResponse image,
                                  NoticeCallToActionResponse callToAction, Instant displayEndsAt) {
}
