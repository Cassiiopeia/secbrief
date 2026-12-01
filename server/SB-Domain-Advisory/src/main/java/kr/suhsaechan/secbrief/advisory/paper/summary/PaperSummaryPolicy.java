package kr.suhsaechan.secbrief.advisory.paper.summary;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysisPolicy;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.policy.PoliteSentencePolicy;

/**
 * 논문 요약 초안 검증 (AI 호출 없음): 빈 필수값, 길이, 해요체가 아닌 문장, 초록·제목에 없는 수치, 원문에 없는 한자, 모르는 분야
 * 문제 1개 = 영어 한 줄 (고쳐 쓰기 지시에 그대로 실림)
 */
public final class PaperSummaryPolicy {

    // 숫자 낱말 (1,234 · 45.0 · 8): 쉼표는 비교 전에 뺌
    private static final Pattern NUMBER_TOKEN = Pattern.compile("(?<![\\p{L}\\d.])\\d+(?:[.,]\\d+)*");
    // 한 자리 정수 뒤에 이 글자가 오면 수치로 봄 (그 밖의 한 자리 정수는 "3가지" 같은 개수 표현이라 검사하지 않음)
    private static final Pattern MEASURE_SUFFIX = Pattern.compile("^\\s*(%|배|퍼센트|x|×)");
    private static final int MAXIMUM_TRANSLATED_TITLE_LENGTH = 80;
    // 해요체 문제 문구 (논문 요약·트렌드 단락 공통, 고쳐 쓰기 지시에 그대로 실림)
    static final String NOT_POLITE_PROBLEM_FORMAT = "%s must end every sentence in Korean 해요체 \"~요.\", rewrite: %s";

    private PaperSummaryPolicy() {
    }

    /** 문제 목록 (빈 목록이면 통과) */
    public static List<String> findProblems(PaperSummaryDraft draft, PaperSummaryRequest request) {
        List<String> problems = new ArrayList<>();
        PaperSummary summary = draft.summary();
        addMissingProblems(draft, problems);
        if (!problems.isEmpty()) {
            return problems;
        }
        addLengthProblem(problems, "translatedTitle", draft.translatedTitle(), MAXIMUM_TRANSLATED_TITLE_LENGTH);
        addLengthProblem(problems, "oneLine", summary.oneLine(), PaperSummaryPrompt.MAXIMUM_ONE_LINE_LENGTH);
        addLengthProblem(problems, "problem", summary.problem(), PaperSummaryPrompt.MAXIMUM_KEY_POINT_LENGTH);
        addLengthProblem(problems, "approach", summary.approach(), PaperSummaryPrompt.MAXIMUM_KEY_POINT_LENGTH);
        addLengthProblem(problems, "result", summary.result(), PaperSummaryPrompt.MAXIMUM_KEY_POINT_LENGTH);
        if (summary.keywords().size() > PaperSummaryPrompt.MAXIMUM_KEYWORD_COUNT) {
            problems.add("keywords must have at most " + PaperSummaryPrompt.MAXIMUM_KEYWORD_COUNT + " items");
        }
        for (String numberToken : findNumbersNotInSource(toAllText(draft), request.title() + " " + request.abstractText())) {
            problems.add("number " + numberToken + " is not in the abstract or title");
        }
        for (String hanja : ArticleTitleAnalysisPolicy.findHanjaNotInOriginal(request.title(), toAllText(draft))) {
            problems.add("remove Hanja " + hanja + ", write it in Hangul");
        }
        // 문장 필드 4개 해요체 (제목·키워드는 명사 그대로, 수치 문제 뒤: 실패 사유 첫 줄은 수치 우선)
        addNotPoliteProblem(problems, "oneLine", summary.oneLine());
        addNotPoliteProblem(problems, "problem", summary.problem());
        addNotPoliteProblem(problems, "approach", summary.approach());
        addNotPoliteProblem(problems, "result", summary.result());
        boolean isKnownTopic = request.topicChoices().stream().anyMatch(choice -> choice.code().equals(draft.topicCode()));
        if (!isKnownTopic) {
            problems.add("topicCode must be one of the topic choices");
        }
        return problems;
    }

    /** 글 속 수치 중 원문에 없는 것 (값으로 비교: 45 와 45.0 은 같음, 트렌드 단락 검증도 씀) */
    public static Set<String> findNumbersNotInSource(String summaryText, String sourceText) {
        Set<BigDecimal> sourceNumbers = new LinkedHashSet<>();
        Matcher sourceMatcher = NUMBER_TOKEN.matcher(sourceText);
        while (sourceMatcher.find()) {
            toNumber(sourceMatcher.group()).ifPresent(sourceNumbers::add);
        }
        Set<String> missingNumbers = new LinkedHashSet<>();
        Matcher summaryMatcher = NUMBER_TOKEN.matcher(summaryText);
        while (summaryMatcher.find()) {
            String numberToken = summaryMatcher.group();
            if (isCountWord(numberToken, summaryText.substring(summaryMatcher.end()))) {
                continue;
            }
            boolean isInSource = toNumber(numberToken).map(sourceNumbers::contains).orElse(true);
            if (!isInSource) {
                missingNumbers.add(numberToken);
            }
        }
        return missingNumbers;
    }

    // 한 자리 정수 + 단위 없음 = 개수 표현 ("3가지", "2단계")
    private static boolean isCountWord(String numberToken, String followingText) {
        return numberToken.length() == 1 && !MEASURE_SUFFIX.matcher(followingText).find();
    }

    private static Optional<BigDecimal> toNumber(String numberToken) {
        try {
            return Optional.of(new BigDecimal(numberToken.replace(",", "")).stripTrailingZeros());
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private static void addMissingProblems(PaperSummaryDraft draft, List<String> problems) {
        PaperSummary summary = draft.summary();
        if (draft.translatedTitle() == null) {
            problems.add("translatedTitle is empty");
        }
        if (summary.oneLine() == null) {
            problems.add("oneLine is empty");
        }
        if (summary.problem() == null || summary.approach() == null || summary.result() == null) {
            problems.add("problem, approach and result must all be written");
        }
    }

    private static void addLengthProblem(List<String> problems, String fieldName, String text, int maximumLength) {
        if (text.length() > maximumLength) {
            problems.add(fieldName + " must be at most " + maximumLength + " characters");
        }
    }

    private static void addNotPoliteProblem(List<String> problems, String fieldName, String text) {
        PoliteSentencePolicy.findNonPoliteSentence(text)
                .ifPresent(sentence -> problems.add(NOT_POLITE_PROBLEM_FORMAT.formatted(fieldName, sentence)));
    }

    private static String toAllText(PaperSummaryDraft draft) {
        PaperSummary summary = draft.summary();
        return String.join(" ", Stream.concat(
                        Stream.of(draft.translatedTitle(), summary.oneLine(), summary.problem(), summary.approach(),
                                summary.result()),
                        summary.keywords().stream())
                .filter(Objects::nonNull)
                .toList());
    }
}
