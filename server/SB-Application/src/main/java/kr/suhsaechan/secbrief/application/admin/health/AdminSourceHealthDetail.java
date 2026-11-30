package kr.suhsaechan.secbrief.application.admin.health;

import java.util.List;
import kr.suhsaechan.secbrief.application.health.HealthCheckPreview;

/**
 * 출처 상태 화면 묶음: 출처(id·code·이름·주기·켜짐), 기준선(학습 중·관찰 일수·게시 수·요일별), 감시 항목별 지금 판정·기준, 최근 14일, 감지 기록
 */
public record AdminSourceHealthDetail(long sourceId, String sourceCode, String displayName, int intervalMinutes,
                                      boolean isSourceEnabled, boolean isBaselineLearning, int baselineObservedDayCount,
                                      long baselineArticleCount, List<AdminSourceHealthWeekdayRow> weekdayRows,
                                      List<HealthCheckPreview> previews, List<AdminSourceHealthDayRow> dayRows,
                                      List<AdminHealthIncidentRow> incidentHistory) {
}
