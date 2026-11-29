package kr.suhsaechan.secbrief.application.admin.notification;

import kr.suhsaechan.secbrief.member.constant.AlertCategory;

/**
 * 알림 1건에 묶인 기사 1행 (알린 순서): 순서(1부터), 기사 번호, 제목(번역 제목 우선), 출처, 이 기사의 알림 종류
 */
public record AdminNotificationArticleRow(int displayPosition, long articleId, String title, String sourceName,
                                          AlertCategory alertCategory) {
}
