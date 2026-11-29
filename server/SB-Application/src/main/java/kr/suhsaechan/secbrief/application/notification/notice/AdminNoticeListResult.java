package kr.suhsaechan.secbrief.application.notification.notice;

import java.util.Map;
import org.springframework.data.domain.Page;

/**
 * 관리자 공지 표 결과: 한 쪽 행, 고른 상태 필터(ALL 또는 노출 상태 이름), 필터별 건수 (ALL 먼저 > 상태 선언 순)
 */
public record AdminNoticeListResult(Page<AdminNoticeRow> rows, String statusName, Map<String, Long> countByStatusName) {
}
