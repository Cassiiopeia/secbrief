package kr.suhsaechan.secbrief.advisory.summary.quality;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysisPolicy;
import kr.suhsaechan.secbrief.advisory.policy.SourceGroundingPolicy;
import kr.suhsaechan.secbrief.advisory.summary.AffectedTarget;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;

/**
 * 저장한 브리핑 품질 점검 (순수 함수, AI 호출 없음): 브리핑 글 > 원문 제목·원문 글·사실 값과 대조 > 의심 목록
 * 원문 글이 있으면 사유 8개, 없으면 원문 글이 필요 없는 3개만 (BriefSuspicionKind.isSourceTextRequired)
 * 같은 사유·값은 한 번만 (여러 필드면 필드 이름을 이음, 값 순서 = 브리핑 순서)
 */
public final class BriefQualityPolicy {

    // 무슨 일 최소 길이 (운영 브리핑 1,690건 하위 5% 55자, 이보다 짧으면 사건 설명이 빠짐)
    public static final int MINIMUM_WHAT_HAPPENED_LENGTH = 30;

    // 필드 화면 이름 6개 (관리자 화면·예시 글), 같은 값이 여러 필드에 있을 때 잇는 기호
    static final String FIELD_LABEL_DELIMITER = "·";
    static final String ONE_LINE_LABEL = "한 줄 결론";
    static final String WHAT_HAPPENED_LABEL = "무슨 일";
    static final String WHY_IT_MATTERS_LABEL = "왜 중요";
    static final String AFFECTED_TARGET_LABEL = "영향 대상";
    static final String AFFECTED_DETAIL_LABEL = "영향 대상 조건";
    static final String ACTIONS_LABEL = "대응";

    private static final Pattern CVE_ID = Pattern.compile("(?i)CVE-\\d{4}-\\d{4,}");
    // CVSS 점수 자리: "CVSS ... 9.8" (25자 안, 줄바꿈 없음) 또는 "9.8점"
    private static final Pattern CVSS_CONTEXT_SCORE = Pattern.compile("(?i)CVSS[^\\n]{0,25}?(?<![\\d.])(\\d{1,2}\\.\\d)(?![\\d.])");
    private static final Pattern POINT_SCORE = Pattern.compile("(?<![\\d.])(\\d{1,2}\\.\\d)\\s*점");
    // CVSS 버전 표기 (CVSS 3.1 기준 9.8점 의 3.1): 점수로 보지 않음
    private static final Set<String> CVSS_VERSION_TOKENS = Set.of("2.0", "3.0", "3.1", "4.0");
    // 숫자를 품은 낱말 앞뒤 문장 부호·괄호 (근거 표시에서 뺌), 근거로 보일 낱말 최대 길이
    private static final Pattern WORD_EDGE_PUNCTUATION = Pattern.compile("^[\\p{Punct}「」()]+|[\\p{Punct}「」()]+$");
    private static final int MAXIMUM_CONTAINING_WORD_LENGTH = 40;
    // 버전 낱말 후보: 영어·숫자를 버전 기호(. ~ + _ -)로 이은 묶음 (3.11-1.1~deb13u2, v2.4.1, 1.0.2k)
    private static final Pattern VERSION_WORD_CANDIDATE = Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9.~+_-]*[A-Za-z0-9])?");
    private static final Pattern DOTTED_NUMBER = Pattern.compile("\\d+\\.\\d+");
    // 숫자만인 표기 (4.9.1, 1,200): 버전 낱말이 아니라 숫자 표기 그대로 봄
    private static final Pattern NUMBER_ONLY = Pattern.compile("\\d+(?:[.,]\\d+)*");
    private static final Pattern WHITESPACE_RUN = Pattern.compile("[\\s\\u00A0]+");
    // 가나 (번역 이상: 원문에 없는 일본 글자)
    private static final Pattern KANA = Pattern.compile("[\\u3040-\\u30FF]");
    // 고유 정보 표시: 영어 낱말 2자 이상, 숫자 (일반 문구 판정)
    private static final Pattern LATIN_WORD = Pattern.compile("[A-Za-z]{2,}");
    private static final Pattern DIGIT = Pattern.compile("\\d");
    // 제목과 겹치는지 볼 한글 낱말 (3자 이상: 조사 붙은 짧은 말 "보안"·"취약점"은 흔해서 뺌)
    private static final Pattern HANGUL = Pattern.compile("[가-힣]");
    private static final Pattern HANGUL_WORD = Pattern.compile("[가-힣]{3,}");
    private static final Set<String> COMMON_HANGUL_WORDS = Set.of("취약점", "취약점이", "취약점을", "업데이트", "업데이트를",
            "업데이트가", "보안업데이트", "발표했어요", "권고했어요", "공격자가", "사용자는", "사용자가");

    private BriefQualityPolicy() {
    }

    /** 점검 1건: 범위 판정 > 필드별 사유 확인 > 같은 사유·값 합치기 > 의심 목록 */
    public static BriefQualityReport inspect(ArticleBrief brief, BriefQualitySource source) {
        BriefCheckScope scope = source.toScope();
        String groundingText = source.toGroundingText();
        List<BriefSuspicion> suspicions = new ArrayList<>();
        Map<String, String> textByFieldLabel = toTextByFieldLabel(brief);

        // 글 필드 공통 (값: CVSS > CVE > 버전·숫자 > 번역 이상)
        for (Map.Entry<String, String> field : textByFieldLabel.entrySet()) {
            findCvssMismatches(field.getKey(), field.getValue(), source, suspicions);
            if (scope == BriefCheckScope.FULL) {
                findCveNotInSource(field.getKey(), field.getValue(), groundingText, suspicions);
                findNumbersNotInSource(field.getKey(), field.getValue(), source, groundingText, suspicions);
                findForeignScript(field.getKey(), field.getValue(), groundingText, suspicions);
            }
        }
        // 영향 대상 이름: 원문에 그 글자대로
        if (scope == BriefCheckScope.FULL) {
            brief.affected().stream().map(AffectedTarget::target).map(BriefQualityPolicy::toSingleLine)
                    .filter(target -> !target.isEmpty() && !SourceGroundingPolicy.isWrittenInSource(groundingText, target))
                    .distinct()
                    .forEach(target -> suspicions.add(new BriefSuspicion(BriefSuspicionKind.PRODUCT_NOT_IN_SOURCE,
                            AFFECTED_TARGET_LABEL, target, "원문에 이 이름이 없음")));
        }
        // 글 전체: 너무 짧음, 일반 문구
        String whatHappened = toSingleLine(brief.whatHappened());
        if (whatHappened.length() < MINIMUM_WHAT_HAPPENED_LENGTH) {
            suspicions.add(new BriefSuspicion(BriefSuspicionKind.TOO_SHORT, WHAT_HAPPENED_LABEL, whatHappened,
                    whatHappened.length() + "자 (" + MINIMUM_WHAT_HAPPENED_LENGTH + "자 미만)"));
        }
        if (isGeneric(brief, source)) {
            suspicions.add(new BriefSuspicion(BriefSuspicionKind.GENERIC, WHAT_HAPPENED_LABEL, whatHappened,
                    "제품·숫자·제목 낱말이 없음"));
        }
        return new BriefQualityReport(scope, toMergedByValue(suspicions));
    }

    // CVSS 점수가 알려진 점수와 다르고 원문 글에도 없음 (원문 글이 다른 점수를 적은 건 원문 그대로라 뺌)
    private static void findCvssMismatches(String fieldLabel, String text, BriefQualitySource source,
                                           List<BriefSuspicion> suspicions) {
        Optional<BigDecimal> knownScore = source.findKnownCvssScore();
        if (knownScore.isEmpty()) {
            return;
        }
        Set<String> sourceTextScores = source.hasSourceText() ? toScoreTokens(source.sourceText()) : Set.of();
        toScoreTokens(text).stream()
                .filter(score -> new BigDecimal(score).compareTo(knownScore.get()) != 0 && !sourceTextScores.contains(score))
                .forEach(score -> addOnce(suspicions, new BriefSuspicion(BriefSuspicionKind.CVSS_MISMATCH, fieldLabel, score,
                        "사실 값 CVSS 점수 " + knownScore.get().toPlainString())));
    }

    private static void findCveNotInSource(String fieldLabel, String text, String groundingText, List<BriefSuspicion> suspicions) {
        String upperGroundingText = groundingText.toUpperCase(Locale.ROOT);
        Matcher matcher = CVE_ID.matcher(text);
        while (matcher.find()) {
            String cveId = matcher.group().toUpperCase(Locale.ROOT);
            if (!upperGroundingText.contains(cveId)) {
                addOnce(suspicions, new BriefSuspicion(BriefSuspicionKind.CVE_NOT_IN_SOURCE, fieldLabel, cveId, null));
            }
        }
    }

    // 숫자: CVE 번호·알려진 CVSS 점수는 따로 봐서 빼고, 버전 낱말 > 남은 숫자 표기 (점이 있으면 버전 아니면 숫자, 옮긴 달 이름·수 낱말은 허용)
    private static void findNumbersNotInSource(String fieldLabel, String text, BriefQualitySource source, String groundingText,
                                               List<BriefSuspicion> suspicions) {
        String textWithoutCveIds = CVE_ID.matcher(text).replaceAll(" ");
        List<String> versionWords = findVersionWords(textWithoutCveIds);
        // 버전 낱말은 낱말째 근거 1개 (안의 숫자를 [숫자]로 또 세지 않음, #184)
        versionWords.stream()
                .filter(versionWord -> !SourceGroundingPolicy.isWrittenInSource(groundingText, versionWord)
                        && !SourceGroundingPolicy.findUngroundedNumbers(groundingText, versionWord).isEmpty())
                .forEach(versionWord -> addOnce(suspicions,
                        new BriefSuspicion(BriefSuspicionKind.VERSION_NOT_IN_SOURCE, fieldLabel, versionWord, null)));
        String remainingText = toTextWithoutWords(textWithoutCveIds, versionWords);
        Set<String> knownScoreTokens = source.findKnownCvssScore().map(score -> Set.of(score.toPlainString())).orElse(Set.of());
        for (String numberToken : SourceGroundingPolicy.findUngroundedNumbers(groundingText, remainingText)) {
            if (knownScoreTokens.contains(numberToken) || toScoreTokens(text).contains(numberToken)) {
                continue;
            }
            BriefSuspicionKind kind = numberToken.contains(".") ? BriefSuspicionKind.VERSION_NOT_IN_SOURCE
                    : BriefSuspicionKind.NUMBER_NOT_IN_SOURCE;
            addOnce(suspicions, new BriefSuspicion(kind, fieldLabel, numberToken, toContainingWordNote(remainingText, numberToken)));
        }
    }

    // 버전 낱말: 점 있는 숫자를 품고 숫자만은 아닌 묶음 (나온 순서, 중복 제거, 근거로 보일 최대 길이 안)
    private static List<String> findVersionWords(String text) {
        return VERSION_WORD_CANDIDATE.matcher(text).results().map(match -> match.group())
                .filter(word -> DOTTED_NUMBER.matcher(word).find() && !NUMBER_ONLY.matcher(word).matches()
                        && word.length() <= MAXIMUM_CONTAINING_WORD_LENGTH)
                .distinct()
                .toList();
    }

    // 낱말 자리를 공백으로 (더 긴 버전 낱말의 일부는 그대로)
    private static String toTextWithoutWords(String text, List<String> words) {
        String remainingText = text;
        for (String word : words) {
            remainingText = Pattern.compile("(?<![A-Za-z0-9])(?<![A-Za-z0-9][.~+_-])" + Pattern.quote(word)
                    + "(?![A-Za-z0-9]|[.~+_-]+[A-Za-z0-9])")
                    .matcher(remainingText).replaceAll(" ");
        }
        return remainingText;
    }

    // 숫자가 영어·기호 낱말 속에 있으면 그 낱말을 근거로 (예: deb13u2 의 2 > 「3.11-1.1~deb13u2」 속 값), 아니면 null
    private static String toContainingWordNote(String text, String numberToken) {
        Matcher matcher = Pattern.compile("(?<![\\d.,])" + Pattern.quote(numberToken) + "(?![\\d])").matcher(text);
        if (!matcher.find()) {
            return null;
        }
        int wordStart = matcher.start();
        while (wordStart > 0 && !Character.isWhitespace(text.charAt(wordStart - 1))) {
            wordStart--;
        }
        int wordEnd = matcher.end();
        while (wordEnd < text.length() && !Character.isWhitespace(text.charAt(wordEnd))) {
            wordEnd++;
        }
        String containingWord = WORD_EDGE_PUNCTUATION.matcher(text.substring(wordStart, wordEnd)).replaceAll("");
        // 한글이 붙은 낱말(12곳이에요)은 숫자만으로 충분
        if (containingWord.equals(numberToken) || containingWord.length() > MAXIMUM_CONTAINING_WORD_LENGTH
                || HANGUL.matcher(containingWord).find()) {
            return null;
        }
        return "「" + containingWord + "」 속 값, 원문·사실 값에 없음";
    }

    private static void findForeignScript(String fieldLabel, String text, String groundingText, List<BriefSuspicion> suspicions) {
        List<String> foreignLetters = new ArrayList<>(ArticleTitleAnalysisPolicy.findHanjaNotInOriginal(groundingText, text));
        KANA.matcher(text).results().map(match -> match.group())
                .filter(kana -> !groundingText.contains(kana) && !foreignLetters.contains(kana))
                .forEach(foreignLetters::add);
        if (!foreignLetters.isEmpty()) {
            addOnce(suspicions, new BriefSuspicion(BriefSuspicionKind.FOREIGN_SCRIPT, fieldLabel, String.join("", foreignLetters),
                    "원문에 없는 한자·가나"));
        }
    }

    // 일반 문구: 한 줄 결론 + 무슨 일에 영어 낱말·숫자·영향 대상이 없고, 제목(원문·번역)과 겹치는 한글 낱말도 없음
    private static boolean isGeneric(ArticleBrief brief, BriefQualitySource source) {
        String leadText = toSingleLine(brief.oneLine()) + " " + toSingleLine(brief.whatHappened());
        if (LATIN_WORD.matcher(leadText).find() || DIGIT.matcher(leadText).find() || !brief.affected().isEmpty()) {
            return false;
        }
        Set<String> titleWords = toDistinctiveHangulWords(source.title() + " "
                + (source.translatedTitle() == null ? "" : source.translatedTitle()));
        return toDistinctiveHangulWords(leadText).stream().noneMatch(word -> titleWords.stream()
                .anyMatch(titleWord -> titleWord.startsWith(word.substring(0, 3)) || word.startsWith(titleWord.substring(0, 3))));
    }

    private static Set<String> toDistinctiveHangulWords(String text) {
        return HANGUL_WORD.matcher(text).results().map(match -> match.group())
                .filter(word -> !COMMON_HANGUL_WORDS.contains(word))
                .collect(Collectors.toSet());
    }

    // CVSS 점수 자리의 숫자 (CVSS 버전 표기는 "점"이 붙은 것만 점수)
    private static Set<String> toScoreTokens(String text) {
        Set<String> scores = CVSS_CONTEXT_SCORE.matcher(text).results().map(match -> match.group(1))
                .filter(score -> !CVSS_VERSION_TOKENS.contains(score))
                .collect(Collectors.toSet());
        POINT_SCORE.matcher(text).results().map(match -> match.group(1)).forEach(scores::add);
        return scores;
    }

    // 브리핑 글 필드 (화면 이름 > 글): 목록 항목은 줄로 이음, 빈 필드는 뺌
    private static Map<String, String> toTextByFieldLabel(ArticleBrief brief) {
        Map<String, String> textByFieldLabel = new LinkedHashMap<>();
        putIfPresent(textByFieldLabel, ONE_LINE_LABEL, toSingleLine(brief.oneLine()));
        putIfPresent(textByFieldLabel, WHAT_HAPPENED_LABEL, toSingleLine(brief.whatHappened()));
        putIfPresent(textByFieldLabel, WHY_IT_MATTERS_LABEL, toSingleLine(brief.whyItMatters()));
        putIfPresent(textByFieldLabel, AFFECTED_DETAIL_LABEL, brief.affected().stream().map(AffectedTarget::detail)
                .map(BriefQualityPolicy::toSingleLine).filter(detail -> !detail.isEmpty()).collect(Collectors.joining("\n")));
        putIfPresent(textByFieldLabel, ACTIONS_LABEL, brief.actions().stream().map(BriefQualityPolicy::toSingleLine)
                .collect(Collectors.joining("\n")));
        return textByFieldLabel;
    }

    private static void putIfPresent(Map<String, String> textByFieldLabel, String fieldLabel, String text) {
        if (!text.isBlank()) {
            textByFieldLabel.put(fieldLabel, text);
        }
    }

    // 같은 사유·값 > 1건 (필드 이름을 나온 순서로 이음, 근거는 첫 건): 의심 값 수·추천 판정이 다른 값 수 기준 (#184)
    private static List<BriefSuspicion> toMergedByValue(List<BriefSuspicion> suspicions) {
        Map<String, BriefSuspicion> mergedByKindAndValue = new LinkedHashMap<>();
        for (BriefSuspicion suspicion : suspicions) {
            mergedByKindAndValue.merge(suspicion.kind().name() + " " + suspicion.value(), suspicion,
                    (first, next) -> first.fieldLabel().equals(next.fieldLabel()) ? first
                            : new BriefSuspicion(first.kind(), first.fieldLabel() + FIELD_LABEL_DELIMITER + next.fieldLabel(),
                                    first.value(), first.groundingNote()));
        }
        return List.copyOf(mergedByKindAndValue.values());
    }

    private static void addOnce(List<BriefSuspicion> suspicions, BriefSuspicion suspicion) {
        if (!suspicions.contains(suspicion)) {
            suspicions.add(suspicion);
        }
    }

    private static String toSingleLine(String text) {
        return text == null ? "" : WHITESPACE_RUN.matcher(text).replaceAll(" ").strip();
    }
}
