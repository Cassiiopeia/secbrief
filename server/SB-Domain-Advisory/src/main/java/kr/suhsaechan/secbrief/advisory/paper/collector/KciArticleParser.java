package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * KCI 논문정보(공공데이터포털 openApiM310List) XML 파싱: 논문 행 > 논문 (제목, 초록, DOI, 링크, 등록일), 전체 건수
 * 열 구성은 공공데이터포털 명세 기준 (실제 키로 확인하지 못함), 행은 ARTI_ID 요소의 부모로 찾음 (감싼 요소 이름에 기대지 않음)
 */
public final class KciArticleParser {

    public static final String VENUE_NAME = "KCI 등재 학술지";

    // resultCode 00 = 정상
    private static final String SUCCESS_RESULT_CODE = "00";
    // RESI_DT 20261130093000 (서울 시각)
    private static final DateTimeFormatter REGISTERED_AT_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String KCI_ARTICLE_VIEW_URL_PREFIX =
            "https://www.kci.go.kr/kciportal/ci/sereArticleSearch/ciSereArtiView.kci?sereArticleSearchBean.artiId=";

    private KciArticleParser() {
    }

    /**
     * 오류 응답(OpenAPI_ServiceResponse returnReasonCode, resultCode 00 아님)은 EXTERNAL_API_ERROR "kci error=코드"
     * 메시지에 인증키를 넣지 않음
     */
    public static KciArticlePage parse(byte[] responseBody) {
        Document document = PaperXmlDocuments.parse(responseBody);
        findFirstText(document, "returnReasonCode").ifPresent(reasonCode -> {
            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR, "kci error=" + reasonCode);
        });
        findFirstText(document, "resultCode")
                .filter(resultCode -> !SUCCESS_RESULT_CODE.equals(resultCode))
                .ifPresent(resultCode -> {
                    throw new CustomException(ErrorCode.EXTERNAL_API_ERROR, "kci error=" + resultCode);
                });
        List<CollectedPaper> papers = new ArrayList<>();
        for (Element articleIdElement : PaperXmlDocuments.findElementsAnywhere(document, "ARTI_ID")) {
            if (articleIdElement.getParentNode() instanceof Element articleRow) {
                toCollectedPaper(articleRow).ifPresent(papers::add);
            }
        }
        return new KciArticlePage(toTotalCount(document), papers);
    }

    private static Optional<CollectedPaper> toCollectedPaper(Element articleRow) {
        String articleId = findRowText(articleRow, "ARTI_ID");
        // 제목: 한글 > 영문 > 외국어
        String title = firstNonNull(findRowText(articleRow, "ARTI_KOR_TITL"),
                findRowText(articleRow, "ARTI_ENG_TITL"), findRowText(articleRow, "ARTI_FOLA_TITL"));
        if (articleId == null || title == null) {
            return Optional.empty();
        }
        String landingUrl = Optional.ofNullable(PaperTextCleaner.toHttpUrlOrNull(findRowText(articleRow, "URL")))
                .orElse(KCI_ARTICLE_VIEW_URL_PREFIX + articleId);
        // 초록: 한글 > 영문 > 외국어 (태그가 섞여 오면 지움)
        String abstractText = PaperTextCleaner.toPlainTextFromHtmlOrNull(firstNonNull(findRowText(articleRow, "KOR_ABST"),
                findRowText(articleRow, "ENG_ABST"), findRowText(articleRow, "FOLA_ABST")));
        return Optional.of(new CollectedPaper(
                articleId,
                PaperTextCleaner.toDoiOrNull(findRowText(articleRow, "DOI")),
                title,
                List.of(),
                VENUE_NAME,
                toRegisteredAt(findRowText(articleRow, "RESI_DT")),
                landingUrl,
                null,
                abstractText,
                false,
                false,
                List.of()));
    }

    private static String findRowText(Element articleRow, String fieldName) {
        return PaperTextCleaner.toCleanTextOrNull(PaperXmlDocuments.findFirstChildText(articleRow, fieldName));
    }

    private static Optional<String> findFirstText(Document document, String elementName) {
        return PaperXmlDocuments.findElementsAnywhere(document, elementName).stream()
                .map(element -> PaperTextCleaner.toCleanTextOrNull(element.getTextContent()))
                .filter(Objects::nonNull)
                .findFirst();
    }

    // 없거나 숫자가 아니면 0
    private static int toTotalCount(Document document) {
        try {
            return findFirstText(document, "totalCount").map(Integer::parseInt).orElse(0);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    // 못 읽으면 null (수집기가 기간 밖으로 보고 버림)
    private static Instant toRegisteredAt(String registeredAtText) {
        if (registeredAtText == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(registeredAtText, REGISTERED_AT_FORMAT).atZone(SeoulCalendar.SEOUL).toInstant();
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static String firstNonNull(String... candidates) {
        return Stream.of(candidates).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
