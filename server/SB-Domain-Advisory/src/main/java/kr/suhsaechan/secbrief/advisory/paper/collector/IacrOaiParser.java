package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * IACR ePrint OAI-PMH(oai_dc) 파싱: record > 논문 (제목, 저자, 주제, 초록, 첫 게시일, 라이선스), 다음 쪽 토큰
 * 삭제 표시(status="deleted") 기록은 버림, 결과 없음(noRecordsMatch)은 빈 쪽
 */
public final class IacrOaiParser {

    public static final String VENUE_NAME = "IACR ePrint 프리프린트";

    // OAI 오류 중 정상으로 보는 코드: 기간 안 등록분 없음
    private static final String NO_RECORDS_MATCH_CODE = "noRecordsMatch";
    private static final String DELETED_STATUS = "deleted";
    // 헤더 식별자 oai:eprint.iacr.org:2026/3090 > 2026/3090
    private static final Pattern EPRINT_ID = Pattern.compile("(\\d{4}/\\d+)$");

    private IacrOaiParser() {
    }

    /** OAI 오류 응답(결과 없음 제외)은 EXTERNAL_API_ERROR "oai error=코드" */
    public static IacrOaiPage parse(byte[] oaiBody) {
        Document document = PaperXmlDocuments.parse(oaiBody);
        for (Element error : PaperXmlDocuments.findElementsAnywhere(document, "error")) {
            String errorCode = error.getAttribute("code");
            if (NO_RECORDS_MATCH_CODE.equals(errorCode)) {
                return new IacrOaiPage(List.of(), null);
            }
            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR, "oai error=" + errorCode);
        }
        List<CollectedPaper> papers = new ArrayList<>();
        for (Element record : PaperXmlDocuments.findElementsAnywhere(document, "record")) {
            toCollectedPaper(record).ifPresent(papers::add);
        }
        return new IacrOaiPage(papers, findResumptionToken(document));
    }

    // 빈 토큰은 마지막 쪽 표시
    private static String findResumptionToken(Document document) {
        return PaperXmlDocuments.findElementsAnywhere(document, "resumptionToken").stream()
                .map(token -> PaperTextCleaner.toCleanTextOrNull(token.getTextContent()))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static Optional<CollectedPaper> toCollectedPaper(Element record) {
        Element header = PaperXmlDocuments.findFirstChild(record, "header");
        if (header == null || DELETED_STATUS.equals(header.getAttribute("status"))) {
            return Optional.empty();
        }
        Optional<String> eprintId = findEprintId(PaperXmlDocuments.findFirstChildText(header, "identifier"));
        List<Element> dublinCoreElements = PaperXmlDocuments.findElementsAnywhere(record, "dc");
        if (eprintId.isEmpty() || dublinCoreElements.isEmpty()) {
            return Optional.empty();
        }
        Element dublinCore = dublinCoreElements.getFirst();
        String title = PaperTextCleaner.toCleanTextOrNull(PaperXmlDocuments.findFirstChildText(dublinCore, "title"));
        String landingUrl = findLandingUrl(dublinCore);
        if (title == null || landingUrl == null) {
            return Optional.empty();
        }
        return Optional.of(new CollectedPaper(
                eprintId.get(),
                null,
                title,
                toCleanTexts(PaperXmlDocuments.findChildTexts(dublinCore, "creator")),
                VENUE_NAME,
                findEarliestDate(PaperXmlDocuments.findChildTexts(dublinCore, "date")),
                landingUrl,
                findFirstHttpUrl(PaperXmlDocuments.findChildTexts(dublinCore, "rights")),
                PaperTextCleaner.stripKnownMarkupTagsOrNull(
                        PaperXmlDocuments.findFirstChildText(dublinCore, "description")),
                true,
                true,
                toCleanTexts(PaperXmlDocuments.findChildTexts(dublinCore, "subject"))));
    }

    private static Optional<String> findEprintId(String identifier) {
        String cleanIdentifier = PaperTextCleaner.toCleanTextOrNull(identifier);
        if (cleanIdentifier == null) {
            return Optional.empty();
        }
        Matcher matcher = EPRINT_ID.matcher(cleanIdentifier);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    // dc:identifier 중 첫 http(s) 주소 (DOI 등 다른 식별자가 섞일 수 있음)
    private static String findLandingUrl(Element dublinCore) {
        return findFirstHttpUrl(PaperXmlDocuments.findChildTexts(dublinCore, "identifier"));
    }

    private static String findFirstHttpUrl(List<String> texts) {
        return texts.stream().map(PaperTextCleaner::toHttpUrlOrNull).filter(Objects::nonNull).findFirst().orElse(null);
    }

    private static List<String> toCleanTexts(List<String> texts) {
        return texts.stream().map(PaperTextCleaner::toCleanTextOrNull).filter(Objects::nonNull).toList();
    }

    // dc:date 여러 개 중 가장 이른 값 = 처음 올린 날 (ISO 시각 또는 날짜만, 못 읽으면 건너뜀)
    private static Instant findEarliestDate(List<String> dateTexts) {
        return dateTexts.stream()
                .map(IacrOaiParser::toInstantOrNull)
                .filter(Objects::nonNull)
                .min(Instant::compareTo)
                .orElse(null);
    }

    private static Instant toInstantOrNull(String dateText) {
        String cleanDate = PaperTextCleaner.toCleanTextOrNull(dateText);
        if (cleanDate == null) {
            return null;
        }
        try {
            return Instant.parse(cleanDate);
        } catch (DateTimeParseException instantException) {
            try {
                return LocalDate.parse(cleanDate).atStartOfDay(ZoneOffset.UTC).toInstant();
            } catch (DateTimeParseException dateException) {
                return null;
            }
        }
    }
}
