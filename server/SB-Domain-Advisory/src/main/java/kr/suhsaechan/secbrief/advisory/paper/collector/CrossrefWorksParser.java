package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.common.json.JsonSupport.OBJECT_MAPPER;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.jsoup.parser.Parser;

/**
 * Crossref works 응답(JSON) 파싱: item > 논문 (DOI, 제목, 저자, 학회·학술지, 게시일, JATS 초록 평문, 라이선스)
 * 학회 이름 낱말이 주어지면 그 낱말을 모두 담은 학회·학술지 글만 (관련도 검색이 다른 학회를 섞어 줌)
 */
public final class CrossrefWorksParser {

    private static final String DOI_LANDING_PREFIX = "https://doi.org/";
    private static final String CREATIVE_COMMONS_HOST = "creativecommons.org";
    // 낱말 거름에서 무시하는 짧은 낱말 기준 (on, of 등)
    private static final int MINIMUM_VENUE_WORD_LENGTH = 3;
    private static final Pattern NON_LETTER_RUN = Pattern.compile("[^\\p{L}]+");
    // JATS 제목(보통 "Abstract")은 초록에서 뺌
    private static final Pattern JATS_TITLE = Pattern.compile("<(?:jats:)?title[^>]*>.*?</(?:jats:)?title>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    // 문단 끝 뒤 공백 (이름공간 붙은 태그는 jsoup 이 인라인으로 봐 문단이 붙어 버림)
    private static final Pattern JATS_BLOCK_END = Pattern.compile("</(?:jats:)?(?:p|sec)>", Pattern.CASE_INSENSITIVE);

    private CrossrefWorksParser() {
    }

    /**
     * requiredVenueWords: 학회·학술지 이름에 모두 들어 있어야 하는 낱말 (소문자, 비면 거르지 않음)
     */
    public static CrossrefWorksPage parse(byte[] responseBody, List<String> requiredVenueWords) {
        JsonNode message = readMessage(responseBody);
        List<CollectedPaper> papers = new ArrayList<>();
        JsonNode items = message.path("items");
        for (JsonNode item : items) {
            toCollectedPaper(item)
                    .filter(paper -> containsAllWords(paper.venueName(), requiredVenueWords))
                    .ifPresent(papers::add);
        }
        return new CrossrefWorksPage(papers, items.size());
    }

    /** DOI 1건 응답(message 가 work 1건) > 초록 평문 (없으면 null, #221) */
    public static String parseWorkAbstractText(byte[] responseBody) {
        JsonNode root;
        try {
            root = OBJECT_MAPPER.readTree(responseBody);
        } catch (IOException exception) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, exception);
        }
        if (root == null || !root.path("message").isObject()) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, "crossref work message is missing");
        }
        return toAbstractText(root.path("message").path("abstract").asText(null));
    }

    /** 학회 검색어 > 거름 낱말 (글자 아닌 것으로 나눔, 3자 미만 버림, 소문자) */
    public static List<String> toRequiredVenueWords(String containerTitleQuery) {
        if (containerTitleQuery == null) {
            return List.of();
        }
        return NON_LETTER_RUN.splitAsStream(containerTitleQuery.toLowerCase(Locale.ROOT))
                .filter(word -> word.length() >= MINIMUM_VENUE_WORD_LENGTH)
                .distinct()
                .toList();
    }

    private static JsonNode readMessage(byte[] responseBody) {
        JsonNode root;
        try {
            root = OBJECT_MAPPER.readTree(responseBody);
        } catch (IOException exception) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, exception);
        }
        if (root == null || !root.path("message").path("items").isArray()) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, "crossref items are missing");
        }
        return root.path("message");
    }

    private static boolean containsAllWords(String venueName, List<String> requiredVenueWords) {
        if (requiredVenueWords.isEmpty()) {
            return true;
        }
        String lowerVenueName = venueName == null ? "" : venueName.toLowerCase(Locale.ROOT);
        return requiredVenueWords.stream().allMatch(lowerVenueName::contains);
    }

    // DOI·제목 없으면 비어 있음
    private static Optional<CollectedPaper> toCollectedPaper(JsonNode item) {
        String doi = PaperTextCleaner.toDoiOrNull(item.path("DOI").asText(null));
        String title = PaperTextCleaner.toPlainTextFromHtmlOrNull(item.path("title").path(0).asText(null));
        if (doi == null || title == null) {
            return Optional.empty();
        }
        String venueName = item.path("container-title").path(0).isTextual()
                ? PaperTextCleaner.toCleanTextOrNull(Parser.unescapeEntities(item.path("container-title").path(0).asText(), false))
                : null;
        return Optional.of(new CollectedPaper(
                doi,
                doi,
                title,
                toAuthorNames(item.path("author")),
                venueName,
                toPublishedAt(item.path("published")).or(() -> toPublishedAt(item.path("created"))).orElse(null),
                DOI_LANDING_PREFIX + doi,
                toLicenseUrl(item.path("license")),
                toAbstractText(item.path("abstract").asText(null)),
                false,
                false,
                List.of()));
    }

    // 라이선스 여러 개 (출판본·저자 원고·TDM) > Creative Commons 주소 먼저, 없으면 첫 번째
    private static String toLicenseUrl(JsonNode licenses) {
        String firstLicenseUrl = null;
        for (JsonNode license : licenses) {
            String licenseUrl = PaperTextCleaner.toHttpUrlOrNull(license.path("URL").asText(null));
            if (licenseUrl != null && licenseUrl.contains(CREATIVE_COMMONS_HOST)) {
                return licenseUrl;
            }
            if (firstLicenseUrl == null) {
                firstLicenseUrl = licenseUrl;
            }
        }
        return firstLicenseUrl;
    }

    // given + family (family 만 있거나 단체 저자 name 이면 그 값)
    private static List<String> toAuthorNames(JsonNode authors) {
        List<String> authorNames = new ArrayList<>();
        for (JsonNode author : authors) {
            String fullName = String.join(" ", List.of(author.path("given").asText(""), author.path("family").asText("")));
            String authorName = PaperTextCleaner.toCleanTextOrNull(fullName);
            if (authorName == null) {
                authorName = PaperTextCleaner.toCleanTextOrNull(author.path("name").asText(null));
            }
            if (authorName != null) {
                authorNames.add(authorName);
            }
        }
        return authorNames;
    }

    // date-parts [[2026, 5]] > 2026-05-01 UTC (월·일 없으면 1)
    private static Optional<Instant> toPublishedAt(JsonNode dateNode) {
        JsonNode dateParts = dateNode.path("date-parts").path(0);
        if (!dateParts.path(0).isInt()) {
            return Optional.empty();
        }
        int month = dateParts.path(1).isInt() ? dateParts.path(1).asInt() : 1;
        int day = dateParts.path(2).isInt() ? dateParts.path(2).asInt() : 1;
        try {
            return Optional.of(LocalDate.of(dateParts.path(0).asInt(), month, day).atStartOfDay(ZoneOffset.UTC).toInstant());
        } catch (DateTimeException exception) {
            return Optional.empty();
        }
    }

    private static String toAbstractText(String jatsAbstract) {
        if (jatsAbstract == null) {
            return null;
        }
        String withoutTitle = JATS_TITLE.matcher(jatsAbstract).replaceAll(" ");
        return PaperTextCleaner.toPlainTextFromHtmlOrNull(JATS_BLOCK_END.matcher(withoutTitle).replaceAll("$0 "));
    }
}
