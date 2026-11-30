package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * arXiv 분야 RSS 파싱: item > 논문 (제목, 저자, 초록, 분류, 게시일, 라이선스)
 * 새 글·교차 게재(new, cross)만, 개정판(replace, replace-cross)은 버림
 */
public final class ArxivRssParser {

    public static final String VENUE_NAME = "arXiv 프리프린트";

    // 받는 게재 종류: new 새 글, cross 다른 분야 글의 교차 게재
    private static final Set<String> ACCEPTED_ANNOUNCE_TYPES = Set.of("new", "cross");
    // 초록 앞머리 "arXiv:2611.35031v1 Announce Type: new \nAbstract:" 까지 지움
    private static final Pattern DESCRIPTION_PREFIX = Pattern.compile("^.*?Abstract:\\s*", Pattern.DOTALL);
    // arXiv ID (판 번호 제외): 2611.35031v1 > 2611.35031, 옛 형식 cs/0101001 포함
    private static final Pattern ARXIV_ID = Pattern.compile(
            "(?:arXiv\\.org:|arxiv\\.org/abs/)((?:\\d{4}\\.\\d{4,5})|(?:[a-z\\-]+(?:\\.[A-Z]{2})?/\\d{7}))(?:v\\d+)?");

    private ArxivRssParser() {
    }

    public static List<CollectedPaper> parse(byte[] rssBody) {
        Document document = PaperXmlDocuments.parse(rssBody);
        List<CollectedPaper> papers = new ArrayList<>();
        for (Element item : PaperXmlDocuments.findElementsAnywhere(document, "item")) {
            toCollectedPaper(item).ifPresent(papers::add);
        }
        return papers;
    }

    // 제목·링크·ID 중 하나라도 없거나 받지 않는 게재 종류면 비어 있음
    private static Optional<CollectedPaper> toCollectedPaper(Element item) {
        String announceType = PaperTextCleaner.toCleanTextOrNull(
                PaperXmlDocuments.findFirstChildText(item, "announce_type"));
        if (announceType != null && !ACCEPTED_ANNOUNCE_TYPES.contains(announceType)) {
            return Optional.empty();
        }
        String title = PaperTextCleaner.toCleanTextOrNull(PaperXmlDocuments.findFirstChildText(item, "title"));
        String landingUrl = PaperTextCleaner.toHttpUrlOrNull(PaperXmlDocuments.findFirstChildText(item, "link"));
        Optional<String> arxivId = findArxivId(PaperXmlDocuments.findFirstChildText(item, "guid"))
                .or(() -> findArxivId(landingUrl));
        if (title == null || landingUrl == null || arxivId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CollectedPaper(
                arxivId.get(),
                null,
                title,
                PaperTextCleaner.splitAuthorNames(PaperXmlDocuments.findFirstChildText(item, "creator")),
                VENUE_NAME,
                toPublishedAt(PaperXmlDocuments.findFirstChildText(item, "pubDate")),
                landingUrl,
                PaperTextCleaner.toHttpUrlOrNull(PaperXmlDocuments.findFirstChildText(item, "rights")),
                toAbstractText(PaperXmlDocuments.findFirstChildText(item, "description")),
                true,
                true,
                PaperXmlDocuments.findChildTexts(item, "category").stream()
                        .map(PaperTextCleaner::toCleanTextOrNull)
                        .filter(category -> category != null)
                        .toList()));
    }

    private static Optional<String> findArxivId(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher matcher = ARXIV_ID.matcher(text);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    // "Abstract:" 가 없으면 설명 전체를 초록으로
    private static String toAbstractText(String description) {
        if (description == null) {
            return null;
        }
        return PaperTextCleaner.stripKnownMarkupTagsOrNull(DESCRIPTION_PREFIX.matcher(description).replaceFirst(""));
    }

    // RFC 1123 (Mon, 30 Nov 2026 00:00:00 -0500), 못 읽으면 null
    private static Instant toPublishedAt(String pubDate) {
        String cleanPubDate = PaperTextCleaner.toCleanTextOrNull(pubDate);
        if (cleanPubDate == null) {
            return null;
        }
        try {
            return ZonedDateTime.parse(cleanPubDate, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (DateTimeParseException exception) {
            return null;
        }
    }
}
