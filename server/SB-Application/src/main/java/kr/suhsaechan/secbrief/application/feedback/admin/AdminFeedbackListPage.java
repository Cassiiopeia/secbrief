package kr.suhsaechan.secbrief.application.feedback.admin;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.member.feedback.FeedbackCategory;
import kr.suhsaechan.secbrief.member.feedback.FeedbackStatus;
import org.springframework.data.domain.Page;

/**
 * 관리자 제보 목록 화면 값: 표 쪽, 상태별 수(탭), 거르기 칸 선택지(종류, 앱 버전)
 */
public record AdminFeedbackListPage(Page<AdminFeedbackRow> rowPage, Map<FeedbackStatus, Long> countByStatus,
                                    long totalCount, List<FeedbackCategory> categories, List<String> appVersions) {
}
