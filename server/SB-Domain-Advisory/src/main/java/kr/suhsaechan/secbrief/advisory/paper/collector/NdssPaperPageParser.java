package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.List;
import java.util.Objects;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * NDSS 논문 페이지 파싱: .paper-data 문단 > 초록 평문 (저자 문단 strong 은 뺌)
 * 원문 HTML 이 p 안에 p 를 넣어 jsoup 이 문단을 나눠도 같은 결과가 되게 strong 안팎 문단을 모두 뺌
 */
public final class NdssPaperPageParser {

    private NdssPaperPageParser() {
    }

    /** 초록 (없으면 null) */
    public static String parseAbstractText(byte[] paperPageHtml, String paperPageUrl) {
        Document document = PaperHtmlDocuments.parse(paperPageHtml, paperPageUrl);
        Element paperData = document.selectFirst(".paper-data");
        if (paperData == null) {
            return null;
        }
        List<String> abstractParagraphs = paperData.select("p").stream()
                .filter(paragraph -> !isAuthorParagraph(paragraph))
                .filter(paragraph -> paragraph.select("p").size() == 1)
                .map(paragraph -> PaperTextCleaner.toCleanTextOrNull(paragraph.text()))
                .filter(Objects::nonNull)
                .toList();
        return abstractParagraphs.isEmpty() ? null : String.join(" ", abstractParagraphs);
    }

    // strong 을 품었거나 strong 안에 있는 문단
    private static boolean isAuthorParagraph(Element paragraph) {
        return !paragraph.select("strong").isEmpty() || paragraph.parents().stream().anyMatch(parent -> parent.is("strong"));
    }
}
