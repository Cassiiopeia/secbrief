package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.paper.PaperTitleKey;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * IEEE S&P 채택 논문 페이지 파싱: div.list-group-item > 논문 (제목, 저자)
 * 논문별 링크·초록 없음 > 공식 링크는 채택 목록 페이지, 식별자는 제목 정규화 키
 */
public final class IeeeSpAcceptedPapersParser {

    private static final String VENUE_NAME_PREFIX = "IEEE S&P ";
    // 저자 줄과 소속 줄의 구분
    private static final String LINE_BREAK_TAG = "<br";

    private IeeeSpAcceptedPapersParser() {
    }

    public static List<CollectedPaper> parse(byte[] acceptedPapersHtml, ConferenceYearUrl yearUrl) {
        Document document = PaperHtmlDocuments.parse(acceptedPapersHtml, yearUrl.url());
        String landingUrl = PaperTextCleaner.toHttpUrlOrNull(yearUrl.url());
        if (landingUrl == null) {
            return List.of();
        }
        List<CollectedPaper> papers = new ArrayList<>();
        for (Element paperItem : document.select("div.list-group-item")) {
            toCollectedPaper(paperItem, landingUrl, VENUE_NAME_PREFIX + yearUrl.year()).ifPresent(papers::add);
        }
        return papers;
    }

    private static Optional<CollectedPaper> toCollectedPaper(Element paperItem, String landingUrl, String venueName) {
        Element titleLink = paperItem.selectFirst("b > a");
        if (titleLink == null) {
            return Optional.empty();
        }
        // 펼침 아이콘(span) 빼고 제목만
        Element titleOnly = titleLink.clone();
        titleOnly.select("span").remove();
        String title = PaperTextCleaner.toCleanTextOrNull(titleOnly.text());
        if (title == null) {
            return Optional.empty();
        }
        return Optional.of(new CollectedPaper(
                PaperTitleKey.of(title),
                null,
                title,
                toAuthorNames(paperItem.selectFirst("div.authorlist")),
                venueName,
                null,
                landingUrl,
                null,
                null,
                false,
                false,
                List.of()));
    }

    // 첫 줄 "이름<sup>1,2</sup>, 이름<sup>3</sup><br />" > 소속 번호(sup) 지우고 쉼표로 나눔
    private static List<String> toAuthorNames(Element authorList) {
        if (authorList == null) {
            return List.of();
        }
        Element authorsWithoutMarks = authorList.clone();
        authorsWithoutMarks.select("sup").remove();
        String authorListHtml = authorsWithoutMarks.html();
        int lineBreakIndex = authorListHtml.indexOf(LINE_BREAK_TAG);
        String firstLineHtml = lineBreakIndex < 0 ? authorListHtml : authorListHtml.substring(0, lineBreakIndex);
        return PaperTextCleaner.splitAuthorNames(Jsoup.parse(firstLineHtml).text());
    }
}
