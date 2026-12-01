package kr.suhsaechan.secbrief.advisory.paper;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.paper.collector.CollectedPaper;
import kr.suhsaechan.secbrief.advisory.summary.SummaryInputHash;
import kr.suhsaechan.secbrief.common.text.TextTruncation;

/**
 * 받은 논문 > 저장 초안: 필수값 확인(식별자·제목·http(s) 출판처 링크) > LaTeX 악센트 풀기(제목·저자) > 길이 맞춤 > 저자 표시 > 게시일 대체 > 초록 해시
 * 필수값이 없으면 empty (수집 기록의 못 읽은 항목으로 셈)
 */
public final class PaperNormalizer {

    // paper 열 길이 (V0.18.5 마이그레이션과 같은 값)
    static final int MAXIMUM_EXTERNAL_ID_LENGTH = 200;
    static final int MAXIMUM_DOI_LENGTH = 200;
    static final int MAXIMUM_TITLE_LENGTH = 1000;
    static final int MAXIMUM_AUTHOR_NAMES_LENGTH = 300;
    static final int MAXIMUM_VENUE_NAME_LENGTH = 200;
    static final int MAXIMUM_URL_LENGTH = 1000;
    static final int MAXIMUM_LICENSE_URL_LENGTH = 500;
    // 표시하는 저자 수 (넘으면 "외 N명")
    static final int DISPLAYED_AUTHOR_COUNT = 3;
    // 요약할 만한 초록 최소 길이 (이보다 짧으면 초록 없음으로 봄)
    static final int MINIMUM_ABSTRACT_LENGTH = 80;

    private PaperNormalizer() {
    }

    public static Optional<PaperDraft> normalize(CollectedPaper collectedPaper, Instant collectedAt) {
        String externalId = toCleanText(collectedPaper.externalId());
        String title = toCleanText(LatexAccentDecoder.toUnicodeText(collectedPaper.title()));
        String landingUrl = toCleanText(collectedPaper.landingUrl());
        if (externalId == null || externalId.length() > MAXIMUM_EXTERNAL_ID_LENGTH || title == null
                || !isWebUrl(landingUrl) || landingUrl.length() > MAXIMUM_URL_LENGTH) {
            return Optional.empty();
        }
        List<String> authorNames = collectedPaper.authorNames().stream()
                .map(LatexAccentDecoder::toUnicodeText)
                .map(PaperNormalizer::toCleanText)
                .filter(Objects::nonNull)
                .toList();
        Instant publishedAt = collectedPaper.publishedAt();
        // 게시일 없음·미래 시각 > 수집 시각으로 대체 (목록 순서가 앞으로 튀지 않게)
        boolean isPublishedAtEstimated = publishedAt == null || publishedAt.isAfter(collectedAt);
        String abstractText = toUsableAbstractText(collectedPaper.abstractText());
        return Optional.of(new PaperDraft(
                externalId,
                toDoi(collectedPaper.doi()),
                PaperTitleKey.of(title),
                truncate(title, MAXIMUM_TITLE_LENGTH),
                truncate(toAuthorDisplay(authorNames), MAXIMUM_AUTHOR_NAMES_LENGTH),
                authorNames.size(),
                truncate(Optional.ofNullable(toCleanText(collectedPaper.venueName())).orElse(""), MAXIMUM_VENUE_NAME_LENGTH),
                isPublishedAtEstimated ? collectedAt : publishedAt,
                isPublishedAtEstimated,
                landingUrl,
                toLicenseUrl(collectedPaper.contentLicenseUrl()),
                abstractText,
                abstractText == null ? null : SummaryInputHash.of(abstractText),
                collectedPaper.isAbstractRetained(),
                collectedPaper.isPreprint(),
                collectedPaper.subjectHints()));
    }

    /** 저자 목록 > 표시 문자열 (앞 3명 + "외 N명", 없으면 빈 문자열) */
    public static String toAuthorDisplay(List<String> authorNames) {
        if (authorNames.size() <= DISPLAYED_AUTHOR_COUNT) {
            return String.join(", ", authorNames);
        }
        return String.join(", ", authorNames.subList(0, DISPLAYED_AUTHOR_COUNT))
                + " 외 " + (authorNames.size() - DISPLAYED_AUTHOR_COUNT) + "명";
    }

    // 공백 정리, 빈 값은 null
    private static String toCleanText(String text) {
        if (text == null) {
            return null;
        }
        String cleanText = text.replaceAll("[\\s\\u00A0]+", " ").trim();
        return cleanText.isEmpty() ? null : cleanText;
    }

    /** 받은 초록 > 요약 입력 (공백 정리, 80자 미만이면 null: 초록 없음) */
    public static String toUsableAbstractText(String abstractText) {
        String cleanText = toCleanText(abstractText);
        return cleanText == null || cleanText.length() < MINIMUM_ABSTRACT_LENGTH ? null : cleanText;
    }

    // DOI: "10." 으로 시작하는 값만, 소문자 (같은 논문 비교용)
    private static String toDoi(String doi) {
        String cleanDoi = toCleanText(doi);
        if (cleanDoi == null || !cleanDoi.startsWith("10.") || cleanDoi.length() > MAXIMUM_DOI_LENGTH) {
            return null;
        }
        return cleanDoi.toLowerCase(Locale.ROOT);
    }

    private static String toLicenseUrl(String licenseUrl) {
        String cleanUrl = toCleanText(licenseUrl);
        return isWebUrl(cleanUrl) && cleanUrl.length() <= MAXIMUM_LICENSE_URL_LENGTH ? cleanUrl : null;
    }

    private static boolean isWebUrl(String url) {
        if (url == null) {
            return false;
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            return uri.getHost() != null && ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static String truncate(String text, int maximumLength) {
        return TextTruncation.truncateKeepingSurrogatePairs(text, maximumLength);
    }
}
