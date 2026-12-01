package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.List;
import java.util.Objects;
import org.w3c.dom.Document;

/**
 * arXiv API 검색 응답(Atom) 파싱: entry > (제목, 초록 평문, 초록 페이지 주소)
 * 검색어 오류도 200 + 오류 entry 로 오므로 제목·초록이 없는 entry 는 버림
 */
public final class ArxivApiParser {

    private ArxivApiParser() {
    }

    public static List<ArxivApiEntry> parse(byte[] atomBody) {
        Document document = PaperXmlDocuments.parse(atomBody);
        return PaperXmlDocuments.findElementsAnywhere(document, "entry").stream()
                .map(entry -> {
                    String title = PaperTextCleaner.toCleanTextOrNull(PaperXmlDocuments.findFirstChildText(entry, "title"));
                    String abstractText = PaperTextCleaner.stripKnownMarkupTagsOrNull(
                            PaperXmlDocuments.findFirstChildText(entry, "summary"));
                    String abstractPageUrl = PaperTextCleaner.toHttpUrlOrNull(PaperXmlDocuments.findFirstChildText(entry, "id"));
                    return title == null || abstractText == null ? null
                            : new ArxivApiEntry(title, abstractText, abstractPageUrl);
                })
                .filter(Objects::nonNull)
                .toList();
    }

    /** 검색 결과 1건 (abstractPageUrl 은 로그용, 없으면 null) */
    public record ArxivApiEntry(String title, String abstractText, String abstractPageUrl) {
    }
}
