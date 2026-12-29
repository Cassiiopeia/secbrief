package kr.suhsaechan.secbrief.application.notification;

import java.util.List;
import kr.suhsaechan.secbrief.member.account.AccountAlertLog;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;

/**
 * 넘친 알림 묶음 글 (순수 함수): "어제 구독한 CVE N개가 더 바뀌었어요" + 악용 확인 CVE 먼저, 나머지 "외 N개"
 */
final class AccountAlertOverflowDigestMessagePolicy {

    static final String CVE_TITLE = "구독한 CVE에 변경이 더 있어요";
    static final String STORY_TITLE = "관심 사안에 새 소식이 더 있어요";

    private AccountAlertOverflowDigestMessagePolicy() {
    }

    static NotificationKind toKind(List<AccountAlertLog> overflows) {
        return countSubjects(overflows, NotificationKind.CVE_CHANGE) > 0
                ? NotificationKind.CVE_CHANGE : NotificationKind.FOLLOWED_STORY_UPDATE;
    }

    static String toTitle(List<AccountAlertLog> overflows) {
        return toKind(overflows) == NotificationKind.CVE_CHANGE ? CVE_TITLE : STORY_TITLE;
    }

    /** overflows 는 악용 확인 먼저 */
    static String toBody(List<AccountAlertLog> overflows) {
        long cveCount = countSubjects(overflows, NotificationKind.CVE_CHANGE);
        long storyCount = countSubjects(overflows, NotificationKind.FOLLOWED_STORY_UPDATE);
        if (cveCount == 0) {
            return "어제 관심 사안 " + storyCount + "건에 새 소식이 더 있었어요";
        }
        String body = "어제 구독한 CVE " + cveCount + "개가 더 바뀌었어요"
                + (storyCount > 0 ? " (관심 사안 " + storyCount + "건도 새 소식)" : "");
        List<String> exploitCveIds = overflows.stream()
                .filter(log -> log.isExploitConfirmed() && log.kind().equals(NotificationKind.CVE_CHANGE.name()))
                .map(AccountAlertLog::subject).distinct().toList();
        if (exploitCveIds.isEmpty()) {
            return body;
        }
        long otherCount = cveCount - 1;
        return body + " · 실제 악용 확인 " + exploitCveIds.getFirst() + (otherCount > 0 ? " 외 " + otherCount + "개" : "");
    }

    private static long countSubjects(List<AccountAlertLog> overflows, NotificationKind kind) {
        return overflows.stream().filter(log -> log.kind().equals(kind.name())).map(AccountAlertLog::subject).distinct().count();
    }
}
