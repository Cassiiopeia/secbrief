package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * NDSS 채택 논문 목록 페이지 파싱: h2.pt-cv-title > 논문 (제목, 논문 페이지, 저자), 초록은 논문 페이지에만
 * 식별자 = 논문 페이지 슬러그 (/ndss-paper/<slug>/)
 */
public final class NdssAcceptedPapersParser {

    private static final String VENUE_NAME_PREFIX = "NDSS ";
    // 논문 페이지 주소의 마지막 경로 조각
    private static final Pattern PAPER_SLUG = Pattern.compile("/ndss-paper/([^/?#]+)");
    // 저자 뒤 괄호 소속 "이름 (소속, 나라)"
    private static final Pattern PARENTHESIZED_AFFILIATION = Pattern.compile("\\([^()]*\\)");

    private NdssAcceptedPapersParser() {
    }

    /** 초록 없는 논문 목록 (초록은 NdssPaperPageParser 로 채움) */
    public static List<CollectedPaper> parse(byte[] acceptedPapersHtml, ConferenceYearUrl yearUrl) {
        Document document = PaperHtmlDocuments.parse(acceptedPapersHtml, yearUrl.url());
        List<CollectedPaper> papers = new ArrayList<>();
        for (Element titleHeading : document.select("h2.pt-cv-title")) {
            toCollectedPaper(titleHeading, VENUE_NAME_PREFIX + yearUrl.year()).ifPresent(papers::add);
        }
        return papers;
    }

    private static Optional<CollectedPaper> toCollectedPaper(Element titleHeading, String venueName) {
        Element titleLink = titleHeading.selectFirst("a");
        if (titleLink == null) {
            return Optional.empty();
        }
        String title = PaperTextCleaner.toCleanTextOrNull(titleLink.text());
        String landingUrl = PaperTextCleaner.toHttpUrlOrNull(titleLink.absUrl("href"));
        Matcher slugMatcher = PAPER_SLUG.matcher(landingUrl == null ? "" : landingUrl);
        if (title == null || !slugMatcher.find()) {
            return Optional.empty();
        }
        return Optional.of(new CollectedPaper(
                slugMatcher.group(1),
                null,
                title,
                toAuthorNames(titleHeading.parent()),
                venueName,
                null,
                landingUrl,
                null,
                null,
                false,
                false,
                List.of()));
    }

    // 같은 목록 칸의 저자 문단 > 괄호 소속 지우고 나눔
    private static List<String> toAuthorNames(Element contentItem) {
        Element authorParagraph = contentItem == null ? null : contentItem.selectFirst(".pt-cv-ctf-display_authors p");
        if (authorParagraph == null) {
            return List.of();
        }
        String authorText = authorParagraph.text();
        // 괄호 안 괄호도 지우게 바깥쪽까지 반복
        String previousText;
        do {
            previousText = authorText;
            authorText = PARENTHESIZED_AFFILIATION.matcher(authorText).replaceAll("");
        } while (!authorText.equals(previousText));
        return PaperTextCleaner.splitAuthorNames(authorText);
    }
}
