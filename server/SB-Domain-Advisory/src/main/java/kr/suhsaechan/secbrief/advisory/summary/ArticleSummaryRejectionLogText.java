package kr.suhsaechan.secbrief.advisory.summary;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 거부된 초안 > 로그 한 줄씩 (순수 함수): 단계, 필드, 사유, 걸린 글 조각만 (원문·초안 전체는 남기지 않음)
 * 숫자 사유는 숫자를 품은 낱말로 보여 줌 ("3" > "3억"): 단위 변환·반올림인지 로그만 보고 알게 (#266)
 */
public final class ArticleSummaryRejectionLogText {

    // 초안 단계 이름: 첫 작성, 고쳐 쓰기
    public static final String FIRST_STAGE = "first";
    public static final String REPAIR_STAGE = "repair";
    public static final String SHORTEN_STAGE = "shorten";
    // 초안 1개에서 남기는 걸린 곳 최대 개수 (필수 필드가 앞에 옴)
    public static final int MAXIMUM_LOGGED_PROBLEM_COUNT = 4;
    // 걸린 글 조각·낱말 1개 최대 길이 (옮겨 싣기 조각은 원문 구간이라 짧게 자름)
    public static final int MAXIMUM_LOGGED_FRAGMENT_LENGTH = 40;

    private static final String TRUNCATION_MARK = "...";
    private static final String TOKEN_SEPARATOR = ", ";
    // 제어·서식 문자 (로그 줄 바꾸기·위조 방지)
    private static final Pattern CONTROL_CHARACTER = Pattern.compile("[\\p{Cc}\\p{Cf}]");
    private static final Pattern WHITESPACE_RUN = Pattern.compile("[\\s\\u00A0]+");

    private ArticleSummaryRejectionLogText() {
    }

    /**
     * 거부된 초안 1개 > 로그 본문 목록 (예: "stage=first, field=whatHappened, reason=has number not in source, token=3억, 7천만")
     * 통과한 검증은 빈 목록
     */
    public static List<String> toRejectionLogLines(String stage, ArticleBrief draft, ArticleSummaryValidation validation) {
        if (validation == null || validation.isAccepted()) {
            return List.of();
        }
        List<String> logLines = new ArrayList<>();
        for (SummaryProblem problem : validation.problems().stream().limit(MAXIMUM_LOGGED_PROBLEM_COUNT).toList()) {
            logLines.add("stage=" + stage + ", field=" + problem.fieldName() + ", reason=" + problem.reason()
                    + toFragmentPart(draft, problem));
        }
        return logLines;
    }

    // 숫자 사유: token=숫자를 품은 낱말들, 그 밖: fragment=걸린 글 조각 (없으면 빈 글)
    private static String toFragmentPart(ArticleBrief draft, SummaryProblem problem) {
        if (problem.fragment() == null) {
            return "";
        }
        if (ArticleSummaryPolicy.REASON_NUMBER_NOT_IN_SOURCE.equals(problem.reason()) && draft != null) {
            return ", token=" + toNumberWords(toFieldText(draft, problem.fieldName()), problem.fragment());
        }
        return ", fragment=" + toLoggableText(problem.fragment());
    }

    // 걸린 숫자 목록("3, 7") > 필드 글에서 그 숫자를 품은 낱말 ("3억, 7천만"), 못 찾으면 숫자 그대로
    private static String toNumberWords(String fieldText, String numberFragment) {
        Set<String> numberWords = new LinkedHashSet<>();
        for (String numberToken : numberFragment.split(TOKEN_SEPARATOR)) {
            // 같은 숫자 묶음만 (2.4.3 의 3, 370 의 3 은 제외)
            Matcher numberWord = Pattern.compile("\\S*(?<![\\d.,])" + Pattern.quote(numberToken) + "(?![.,]?\\d)\\S*")
                    .matcher(fieldText);
            numberWords.add(toLoggableText(numberWord.find() ? numberWord.group() : numberToken));
        }
        return String.join(TOKEN_SEPARATOR, numberWords);
    }

    // 필드 이름 > 그 필드 글 (목록 필드는 항목을 이은 글)
    private static String toFieldText(ArticleBrief draft, String fieldName) {
        if (ArticleSummaryPrompt.ONE_LINE_FIELD.equals(fieldName)) {
            return nullToEmpty(draft.oneLine());
        }
        if (ArticleSummaryPrompt.WHAT_HAPPENED_FIELD.equals(fieldName)) {
            return nullToEmpty(draft.whatHappened());
        }
        if (ArticleSummaryPrompt.WHY_IT_MATTERS_FIELD.equals(fieldName)) {
            return nullToEmpty(draft.whyItMatters());
        }
        if (ArticleSummaryPrompt.ACTIONS_FIELD.equals(fieldName)) {
            return String.join(" ", draft.actions());
        }
        return draft.affected().stream()
                .flatMap(affectedTarget -> Stream.of(affectedTarget.target(), affectedTarget.detail()))
                .map(ArticleSummaryRejectionLogText::nullToEmpty)
                .collect(Collectors.joining(" "));
    }

    /** 로그용 값 정리 (공백·줄바꿈 > 한 칸, 그 밖 제어문자 > ?, 40자 제한) */
    static String toLoggableText(String text) {
        String singleLineText = CONTROL_CHARACTER.matcher(WHITESPACE_RUN.matcher(text).replaceAll(" ")).replaceAll("?").strip();
        return singleLineText.length() > MAXIMUM_LOGGED_FRAGMENT_LENGTH
                ? singleLineText.substring(0, MAXIMUM_LOGGED_FRAGMENT_LENGTH) + TRUNCATION_MARK
                : singleLineText;
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }
}
