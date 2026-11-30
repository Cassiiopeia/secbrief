package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.paper.PaperTitleKey;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * USENIX Security 발표 일정 페이지 파싱: article.node-paper > 논문 (제목, 발표 페이지, 저자, 초록)
 * 식별자 = 학회 키/발표 슬러그 (usenixsecurity26/hu-zhenkai), 게시일 없음
 */
public final class UsenixSessionsParser {

    private static final String VENUE_NAME_PREFIX = "USENIX Security ";
    // 발표 페이지 경로 /conference/usenixsecurity26/presentation/hu-zhenkai
    private static final Pattern PRESENTATION_PATH = Pattern.compile("/conference/([^/]+)/presentation/([^/?#]+)");

    private UsenixSessionsParser() {
    }

    public static List<CollectedPaper> parse(byte[] sessionsHtml, ConferenceYearUrl yearUrl) {
        Document document = PaperHtmlDocuments.parse(sessionsHtml, yearUrl.url());
        List<CollectedPaper> papers = new ArrayList<>();
        for (Element paperArticle : document.select("article.node-paper")) {
            toCollectedPaper(paperArticle, VENUE_NAME_PREFIX + yearUrl.year()).ifPresent(papers::add);
        }
        return papers;
    }

    private static Optional<CollectedPaper> toCollectedPaper(Element paperArticle, String venueName) {
        Element titleLink = paperArticle.selectFirst("h2 a");
        if (titleLink == null) {
            return Optional.empty();
        }
        String title = PaperTextCleaner.toCleanTextOrNull(titleLink.text());
        String landingUrl = PaperTextCleaner.toHttpUrlOrNull(titleLink.absUrl("href"));
        if (title == null || landingUrl == null) {
            return Optional.empty();
        }
        return Optional.of(new CollectedPaper(
                toExternalId(landingUrl, title),
                null,
                title,
                toAuthorNames(paperArticle.selectFirst(".field-name-field-paper-people-text")),
                venueName,
                null,
                landingUrl,
                null,
                toAbstractText(paperArticle.selectFirst(".field-name-field-paper-description-long")),
                false,
                false,
                List.of()));
    }

    // 발표 경로가 아니면 제목 정규화 키
    private static String toExternalId(String landingUrl, String title) {
        Matcher matcher = PRESENTATION_PATH.matcher(landingUrl);
        return matcher.find() ? matcher.group(1) + "/" + matcher.group(2) : PaperTitleKey.of(title);
    }

    // "이름, <em>소속;</em> 이름 and 이름, <em>소속</em>" > 소속(em) 지우고 나눔
    private static List<String> toAuthorNames(Element peopleField) {
        if (peopleField == null) {
            return List.of();
        }
        Element peopleWithoutAffiliation = peopleField.clone();
        peopleWithoutAffiliation.select("em").remove();
        return PaperTextCleaner.splitAuthorNames(peopleWithoutAffiliation.text());
    }

    // 문단 여러 개 > 공백 1칸으로 이음
    private static String toAbstractText(Element descriptionField) {
        if (descriptionField == null) {
            return null;
        }
        List<String> paragraphTexts = descriptionField.select("p").stream()
                .map(paragraph -> PaperTextCleaner.toCleanTextOrNull(paragraph.text()))
                .filter(Objects::nonNull)
                .toList();
        return paragraphTexts.isEmpty()
                ? PaperTextCleaner.toCleanTextOrNull(descriptionField.text())
                : String.join(" ", paragraphTexts);
    }
}
