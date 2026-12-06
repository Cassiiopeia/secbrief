package kr.suhsaechan.secbrief.application.notification;

import java.util.Comparator;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;

/**
 * CVE 변경 알림 글 (순수 함수): 변경들 > "CVE-… · 가장 중요한 변경 외 N건" (값은 원문 그대로, 새로 만든 값 없음)
 * 중요도: 악용 확인 등재 > 철회 > 점수 > 심각도 > 영향 제품 > 그 밖
 */
public final class CveChangeAlertMessagePolicy {

    static final String TITLE = "구독한 CVE에 변경이 있어요";
    // 글에 싣는 값 최대 길이 (영향 제품 목록이 길 수 있음)
    static final int MAXIMUM_VALUE_LENGTH = 60;
    private static final String VALUE_ARROW = " → ";
    private static final List<ArticleChangeKind> KIND_PRIORITY = List.of(ArticleChangeKind.KEV_LISTED,
            ArticleChangeKind.WITHDRAWN, ArticleChangeKind.CVSS_SCORE, ArticleChangeKind.SEVERITY,
            ArticleChangeKind.AFFECTED_PRODUCT);

    private CveChangeAlertMessagePolicy() {
    }

    /** 알림 본문 (changes 가 비어 있으면 CVE 번호만) */
    public static String toBody(String cveId, List<ArticleChange> changes) {
        if (changes.isEmpty()) {
            return cveId;
        }
        ArticleChange mainChange = changes.stream()
                .min(Comparator.comparingInt((ArticleChange change) -> toPriority(change.getChangeKind()))
                        .thenComparing(ArticleChange::getId))
                .orElseThrow();
        String body = cveId + " · " + describe(mainChange);
        return changes.size() > 1 ? body + " 외 " + (changes.size() - 1) + "건" : body;
    }

    // 사실 값은 "라벨 이전 → 지금" (이전 값이 없으면 "라벨 지금"), 값 없는 변경은 라벨만
    static String describe(ArticleChange change) {
        ArticleChangeKind kind = change.getChangeKind();
        if (!kind.isFactChange() || change.getCurrentValue() == null) {
            return kind == ArticleChangeKind.DESCRIPTION ? "원문 설명 변경" : kind.label();
        }
        String currentValue = truncate(change.getCurrentValue());
        return change.getPreviousValue() == null
                ? kind.label() + " " + currentValue
                : kind.label() + " " + truncate(change.getPreviousValue()) + VALUE_ARROW + currentValue;
    }

    private static int toPriority(ArticleChangeKind kind) {
        int index = KIND_PRIORITY.indexOf(kind);
        return index >= 0 ? index : KIND_PRIORITY.size();
    }

    private static String truncate(String value) {
        return value.length() <= MAXIMUM_VALUE_LENGTH ? value : value.substring(0, MAXIMUM_VALUE_LENGTH) + "…";
    }
}
