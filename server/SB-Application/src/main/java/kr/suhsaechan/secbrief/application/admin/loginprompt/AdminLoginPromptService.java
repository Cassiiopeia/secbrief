package kr.suhsaechan.secbrief.application.admin.loginprompt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 관리자 로그인 안내 전환표 (#317): 동작 4개(저장·좋아요·관심 있어요·CVE 대응 기록)별 보임 + 전체 보임·닫음
 * 이미 세는 값(LOGIN_PROMPT_*)만 읽음 (새 카운터 없음)
 */
@Service
@RequiredArgsConstructor
public class AdminLoginPromptService {

    private static final String TOTAL_LABEL = "전체";
    // 동작별 보임 묶음 (앱이 안내를 띄운 동작: sign-in-gate)
    private static final List<ActionShownGroup> ACTION_SHOWN_GROUPS = List.of(
            new ActionShownGroup("저장", ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_SAVE),
            new ActionShownGroup("좋아요", ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_LIKE),
            new ActionShownGroup("관심 있어요", ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_FOLLOW),
            new ActionShownGroup("CVE 대응 기록", ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_CVE));

    private record ActionShownGroup(String actionLabel, ApiUsageGroup shownGroup) {
    }

    private final AdminUsageCountService adminUsageCountService;

    /** 동작별 행 4개 + 전체 행 (전체만 닫음 건수가 있음) */
    public List<AdminLoginPromptRow> loadPromptRows() {
        List<ApiUsageGroup> usageGroups = new ArrayList<>(ACTION_SHOWN_GROUPS.stream().map(ActionShownGroup::shownGroup).toList());
        usageGroups.add(ApiUsageGroup.LOGIN_PROMPT_SHOWN);
        usageGroups.add(ApiUsageGroup.LOGIN_PROMPT_DISMISSED);
        Map<ApiUsageGroup, AdminUsageCountRow> usageByGroup = new HashMap<>();
        adminUsageCountService.summarize(usageGroups).forEach(row -> usageByGroup.put(row.usageGroup(), row));

        List<AdminLoginPromptRow> promptRows = new ArrayList<>();
        for (ActionShownGroup actionShownGroup : ACTION_SHOWN_GROUPS) {
            AdminUsageCountRow shownRow = usageByGroup.get(actionShownGroup.shownGroup());
            promptRows.add(new AdminLoginPromptRow(actionShownGroup.actionLabel(), shownRow.recent7DaysCount(),
                    shownRow.recent30DaysCount(), null, null));
        }
        AdminUsageCountRow totalShownRow = usageByGroup.get(ApiUsageGroup.LOGIN_PROMPT_SHOWN);
        AdminUsageCountRow dismissedRow = usageByGroup.get(ApiUsageGroup.LOGIN_PROMPT_DISMISSED);
        promptRows.add(new AdminLoginPromptRow(TOTAL_LABEL, totalShownRow.recent7DaysCount(),
                totalShownRow.recent30DaysCount(), dismissedRow.recent7DaysCount(), dismissedRow.recent30DaysCount()));
        return promptRows;
    }
}
