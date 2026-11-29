package kr.suhsaechan.secbrief.application.notification.notice;

import java.util.List;

/**
 * 모달 후보 목록 (우선순위 순, 최대 5건): 앱은 "보지 않기"하지 않은 첫 건 하나만 띄움, 없으면 빈 목록
 */
public record NoticeModalListResponse(List<NoticeModalResponse> notices) {
}
