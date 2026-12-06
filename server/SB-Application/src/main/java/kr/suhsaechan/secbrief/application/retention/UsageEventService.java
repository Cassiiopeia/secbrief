package kr.suhsaechan.secbrief.application.retention;

import java.util.EnumSet;
import java.util.Set;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 앱 사용 이벤트 세기 (#127): 앱이 보낼 수 있는 종류 7개만 일별 건수에 +1 (기기 정보 없음, 모르는 값은 무시)
 */
@Service
@RequiredArgsConstructor
public class UsageEventService {

    // 앱이 보내는 종류: 설계 §6.1 6개 + 계정 삭제 때 Apple 토큰 철회 실패 (§3.4)
    static final Set<ApiUsageGroup> APP_REPORTED_GROUPS = EnumSet.of(
            ApiUsageGroup.ARTICLE_SAVE, ApiUsageGroup.ARTICLE_UNSAVE,
            ApiUsageGroup.SUBSCRIBE_PILL_SHOWN, ApiUsageGroup.SUBSCRIBE_PILL_TAPPED,
            ApiUsageGroup.LOGIN_PROMPT_SHOWN, ApiUsageGroup.LOGIN_PROMPT_DISMISSED,
            ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_SAVE, ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_LIKE,
            ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_FOLLOW, ApiUsageGroup.LOGIN_PROMPT_SHOWN_FROM_CVE,
            ApiUsageGroup.ACCOUNT_APPLE_REVOKE_FAILED);

    private final ApiUsageCounter apiUsageCounter;

    public void recordEvent(UsageEventRequest request) {
        if (request == null || request.type() == null) {
            return;
        }
        APP_REPORTED_GROUPS.stream()
                .filter(group -> group.name().equals(request.type().strip()))
                .findFirst()
                .ifPresent(apiUsageCounter::increment);
    }
}
