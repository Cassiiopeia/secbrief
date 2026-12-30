package kr.suhsaechan.secbrief.application.notification;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.account.AccountAlertLog;
import kr.suhsaechan.secbrief.member.account.CveChangeAlertCandidate;

/**
 * 구독 CVE 1건의 이번 알림: 후보 + 알릴 변경들
 */
record CveChangeAlert(CveChangeAlertCandidate candidate, List<ArticleChange> changes) {

    /** '실제 악용 확인'으로 바뀐 것이 있는지 */
    boolean isExploitConfirmed() {
        return changes.stream().anyMatch(change -> change.getChangeKind() == ArticleChangeKind.KEV_LISTED);
    }

    AccountAlertLog toLog() {
        return new AccountAlertLog(candidate.accountId(), NotificationKind.CVE_CHANGE.name(), candidate.cveId(),
                candidate.articleId(), isExploitConfirmed());
    }
}
