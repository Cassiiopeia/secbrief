package kr.suhsaechan.secbrief.application.admin.loginprompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import org.junit.jupiter.api.Test;

/**
 * 로그인 안내 전환표: 동작 3개는 보임만, 전체 행만 닫음 건수 (동작별 닫음은 집계 없음 = null)
 */
class AdminLoginPromptServiceTest {

    private final AdminUsageCountService adminUsageCountService = mock(AdminUsageCountService.class);
    private final AdminLoginPromptService adminLoginPromptService = new AdminLoginPromptService(adminUsageCountService);

    @Test
    void showsShownCountPerActionAndDismissedOnlyInTotal() {
        when(adminUsageCountService.summarize(anyList())).thenReturn(List.of(
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_SAVE, 5, 20),
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_LIKE, 3, 9),
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_FOLLOW, 1, 2),
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_CVE, 2, 6),
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN, 9, 31),
                row(ApiUsageGroup.LOGIN_PROMPT_DISMISSED, 4, 12)));

        List<AdminLoginPromptRow> promptRows = adminLoginPromptService.loadPromptRows();

        assertThat(promptRows).extracting(AdminLoginPromptRow::label).containsExactly("저장", "좋아요", "관심 있어요", "CVE 대응 기록", "전체");
        assertThat(promptRows.get(0).recent7DaysShownCount()).isEqualTo(5);
        assertThat(promptRows.get(0).recent30DaysShownCount()).isEqualTo(20);
        assertThat(promptRows.get(0).recent7DaysDismissedCount()).isNull();
        assertThat(promptRows.get(3).recent7DaysShownCount()).isEqualTo(2);
        assertThat(promptRows.get(4).recent7DaysShownCount()).isEqualTo(9);
        assertThat(promptRows.get(4).recent7DaysDismissedCount()).isEqualTo(4);
        assertThat(promptRows.get(4).recent30DaysDismissedCount()).isEqualTo(12);
    }

    @Test
    void showsZerosWhenNothingCounted() {
        when(adminUsageCountService.summarize(anyList())).thenReturn(List.of(
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_SAVE, 0, 0), row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_LIKE, 0, 0),
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_FOLLOW, 0, 0), row(ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_CVE, 0, 0),
                row(ApiUsageGroup.LOGIN_PROMPT_SHOWN, 0, 0),
                row(ApiUsageGroup.LOGIN_PROMPT_DISMISSED, 0, 0)));

        assertThat(adminLoginPromptService.loadPromptRows()).hasSize(5)
                .allSatisfy(promptRow -> assertThat(promptRow.recent30DaysShownCount()).isZero());
    }

    private static AdminUsageCountRow row(ApiUsageGroup usageGroup, long recent7DaysCount, long recent30DaysCount) {
        return new AdminUsageCountRow(usageGroup, usageGroup.getLabel(), 0, recent7DaysCount, recent30DaysCount);
    }
}
