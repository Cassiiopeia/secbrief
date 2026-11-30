package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

/**
 * 학회 HTML 페이지 읽기 공통: 바이트 > jsoup 문서 (인코딩은 meta 로, 상대 주소 기준은 페이지 주소)
 */
final class PaperHtmlDocuments {

    private PaperHtmlDocuments() {
    }

    /** 형식 오류는 FEED_PARSE_ERROR */
    static Document parse(byte[] htmlBody, String pageUrl) {
        try {
            return Jsoup.parse(new ByteArrayInputStream(htmlBody), null, pageUrl);
        } catch (IOException | RuntimeException exception) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, exception);
        }
    }
}
