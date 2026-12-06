package kr.suhsaechan.secbrief.advisory.ai;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.policy.SourceGroundingPolicy;

/**
 * AI 결과 검증 (번역, 회사·제품 이름, 키워드): 원문에 없는 숫자 표기가 생기면 버림 (버전·건수 지어내기 방지)
 * 번역을 버리는 조건 6개: 국내 항목, 빈 번역, 500자 초과, 원문에 없는 숫자 표기(단위·수 낱말 환산은 허용), 원문과 같음, 원문에 없는 한자 (#87)
 */
public final class ArticleTitleAnalysisPolicy {

    // article.translated_title 열 길이
    public static final int MAXIMUM_TRANSLATED_TITLE_LENGTH = 500;
    // article.subject_name 열 길이
    public static final int MAXIMUM_SUBJECT_NAME_LENGTH = 80;
    // article_keyword.keyword 열 길이
    public static final int MAXIMUM_KEYWORD_LENGTH = 40;
    // 기사 1건의 키워드 최대 개수
    public static final int MAXIMUM_KEYWORD_COUNT = 5;
    private static final String HASHTAG_SIGN = "#";
    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");
    // CVE 번호 모양 (예: CVE-2026-1234): 키워드로 쓰지 않음
    private static final Pattern CVE_ID = Pattern.compile("(?i)CVE-\\d{4}-\\d+");

    private ArticleTitleAnalysisPolicy() {
    }

    /**
     * 받아들일 번역 (trim) 또는 null
     */
    public static String toAcceptedTranslation(String originalTitle, ArticleRegion region, String translatedTitle) {
        return toTranslationRejectionReason(originalTitle, region, translatedTitle) == null ? translatedTitle.strip() : null;
    }

    /**
     * 번역을 버리는 이유 (받아들이면 null): 로그용 영어 한 줄
     * 숫자는 단위·수 낱말을 옮긴 것(700 Million > 7억, Three > 3)이면 근거 있음, 원문에 없는 숫자만 버림
     */
    public static String toTranslationRejectionReason(String originalTitle, ArticleRegion region, String translatedTitle) {
        if (region != ArticleRegion.OVERSEAS || translatedTitle == null) {
            return "not overseas or null";
        }
        String trimmedTranslation = translatedTitle.strip();
        if (trimmedTranslation.isEmpty()) {
            return "empty";
        }
        if (trimmedTranslation.length() > MAXIMUM_TRANSLATED_TITLE_LENGTH) {
            return "too long";
        }
        if (trimmedTranslation.equals(originalTitle.strip())) {
            return "same as original";
        }
        List<String> ungroundedNumbers = SourceGroundingPolicy.findUngroundedNumbersAllowingUnitConversion(originalTitle, trimmedTranslation);
        if (!ungroundedNumbers.isEmpty()) {
            return "number not in source " + ungroundedNumbers;
        }
        List<String> hanjaNotInOriginal = findHanjaNotInOriginal(originalTitle, trimmedTranslation);
        return hanjaNotInOriginal.isEmpty() ? null : "hanja not in original " + hanjaNotInOriginal;
    }

    /**
     * 번역에 있는 한자(CJK 통합 한자) 중 원문에 없는 글자 (나온 순서, 중복 제거). 예: "범위 外 쓰기" > [外]
     * 원문 제목에 있는 한자는 허용 (일본·중국 제품 이름 등)
     */
    public static List<String> findHanjaNotInOriginal(String originalTitle, String translatedTitle) {
        if (translatedTitle == null) {
            return List.of();
        }
        Set<Integer> originalHanjaCodePoints = new HashSet<>();
        originalTitle.codePoints().filter(ArticleTitleAnalysisPolicy::isHanja).forEach(originalHanjaCodePoints::add);
        Set<Integer> foundCodePoints = new HashSet<>();
        List<String> hanjaNotInOriginal = new ArrayList<>();
        translatedTitle.codePoints()
                .filter(codePoint -> isHanja(codePoint) && !originalHanjaCodePoints.contains(codePoint))
                .filter(foundCodePoints::add)
                .forEach(codePoint -> hanjaNotInOriginal.add(Character.toString(codePoint)));
        return List.copyOf(hanjaNotInOriginal);
    }

    // 한자 글자 (유니코드 HAN 문자군: 통합 한자·확장·호환 한자)
    private static boolean isHanja(int codePoint) {
        return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN;
    }

    /**
     * 받아들일 회사·제품 이름 (trim) 또는 null: 원문 제목에 그대로 있는 글자만 (대소문자 무시), 80자 이내
     * 제목에 없는 이름은 AI 가 지어낸 것으로 보고 버림
     */
    public static String toAcceptedSubjectName(String originalTitle, String subjectName) {
        if (subjectName == null) {
            return null;
        }
        String trimmedSubjectName = subjectName.strip();
        if (trimmedSubjectName.isEmpty()
                || trimmedSubjectName.length() > MAXIMUM_SUBJECT_NAME_LENGTH
                || !originalTitle.toLowerCase(Locale.ROOT).contains(trimmedSubjectName.toLowerCase(Locale.ROOT))) {
            return null;
        }
        return trimmedSubjectName;
    }

    /**
     * 받아들일 키워드 목록 (AI 가 준 순서, 최대 5개): # 제거 > 공백 정리 > 불량 제외 > 중복 제외 (대소문자 무시, 먼저 나온 표기 유지)
     * 버리는 조건 4개: 빈 값, 40자 초과, 원문 제목에 없는 숫자 표기, CVE 번호
     */
    public static List<String> toAcceptedKeywords(String originalTitle, List<String> keywords) {
        if (keywords == null) {
            return List.of();
        }
        List<String> acceptedKeywords = new ArrayList<>();
        Set<String> acceptedLowerCaseKeywords = new HashSet<>();
        for (String keyword : keywords) {
            if (acceptedKeywords.size() >= MAXIMUM_KEYWORD_COUNT) {
                break;
            }
            String cleanedKeyword = toCleanedKeyword(keyword);
            if (isAcceptableKeyword(originalTitle, cleanedKeyword)
                    && acceptedLowerCaseKeywords.add(cleanedKeyword.toLowerCase(Locale.ROOT))) {
                acceptedKeywords.add(cleanedKeyword);
            }
        }
        return List.copyOf(acceptedKeywords);
    }

    // # 제거 > 연속 공백 하나로 > trim (null 은 빈 문자열)
    private static String toCleanedKeyword(String keyword) {
        if (keyword == null) {
            return "";
        }
        return WHITESPACE_RUN.matcher(keyword.replace(HASHTAG_SIGN, "")).replaceAll(" ").strip();
    }

    private static boolean isAcceptableKeyword(String originalTitle, String cleanedKeyword) {
        return !cleanedKeyword.isEmpty()
                && cleanedKeyword.length() <= MAXIMUM_KEYWORD_LENGTH
                && !CVE_ID.matcher(cleanedKeyword).find()
                && !SourceGroundingPolicy.hasNumberNotInSource(originalTitle, cleanedKeyword);
    }

}
