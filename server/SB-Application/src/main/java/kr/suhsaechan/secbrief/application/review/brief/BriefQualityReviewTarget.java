package kr.suhsaechan.secbrief.application.review.brief;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBriefJson;
import kr.suhsaechan.secbrief.advisory.summary.SummaryInputHash;

/**
 * 의심 브리핑 검토 대상 키 (review_item.target_key): article:{기사 id}:{브리핑 해시 16자}
 * 브리핑이 바뀌면(다시 쓰기·원문 변경) 새 대상이 됨 > 다시 쓴 브리핑도 새로 점검·검토 (같은 브리핑은 같은 대상)
 */
public final class BriefQualityReviewTarget {

    public static final String KIND_CODE = "BRIEF_QUALITY";
    // 브리핑 해시 길이 (SHA-256 16진수 앞 16자)
    private static final int BRIEF_HASH_LENGTH = 16;
    private static final Pattern TARGET_KEY = Pattern.compile("article:(\\d+):([0-9a-f]+)");

    private BriefQualityReviewTarget() {
    }

    public static String toTargetKey(long articleId, ArticleBrief brief) {
        return "article:" + articleId + ":" + toBriefHash(brief);
    }

    /** 대상 키 > 기사 id (모양이 다르면 빈 값) */
    public static Optional<Long> findArticleId(String targetKey) {
        Matcher matcher = TARGET_KEY.matcher(targetKey);
        return matcher.matches() ? Optional.of(Long.parseLong(matcher.group(1))) : Optional.empty();
    }

    /** 대상 키가 이 브리핑 것인지 (그 사이 브리핑이 바뀌었으면 false) */
    public static boolean isSameBrief(String targetKey, long articleId, ArticleBrief brief) {
        return targetKey.equals(toTargetKey(articleId, brief));
    }

    // 브리핑 필드 5개를 이은 값의 해시 (목록은 저장 JSON 그대로, 공백 정리는 SummaryInputHash)
    private static String toBriefHash(ArticleBrief brief) {
        String briefText = String.join(" ", nullToEmpty(brief.oneLine()), nullToEmpty(brief.whatHappened()),
                nullToEmpty(brief.whyItMatters()), ArticleBriefJson.toAffectedJson(brief.affected()),
                ArticleBriefJson.toActionsJson(brief.actions()));
        return SummaryInputHash.of(briefText).substring(0, BRIEF_HASH_LENGTH);
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }
}
