package kr.suhsaechan.secbrief.advisory.epss;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * FIRST EPSS 공개 API 호출 (인증 없음): CVE 100건씩 쉼표로 묶어 1번 요청
 * 주소: {base-url}?cve=CVE-1,CVE-2,...
 */
@Component
public class EpssApiClient {

    // 한 요청에 묶는 CVE 수 (FIRST 문서 기본 쪽 크기 100)
    public static final int MAXIMUM_CVES_PER_REQUEST = 100;
    // 화면 출처 링크 (EPSS 설명 페이지)
    public static final String EPSS_SOURCE_URL = "https://www.first.org/epss/";
    private static final String CVE_SEPARATOR = ",";

    private final FeedHttpClient feedHttpClient;
    private final String baseUrl;

    public EpssApiClient(FeedHttpClient feedHttpClient,
                         @Value("${secbrief.source-change.epss-base-url}") String baseUrl) {
        this.feedHttpClient = feedHttpClient;
        this.baseUrl = baseUrl;
    }

    /** CVE 최대 100건 > FIRST 가 값을 준 것만 (요청·파싱 실패는 그대로 던짐) */
    public List<EpssScore> fetchScores(List<String> cveIds) {
        if (cveIds.isEmpty()) {
            return List.of();
        }
        if (cveIds.size() > MAXIMUM_CVES_PER_REQUEST) {
            throw new IllegalArgumentException("too many cve ids : " + cveIds.size());
        }
        return EpssResponseParser.parse(feedHttpClient.fetch(baseUrl + "?cve=" + String.join(CVE_SEPARATOR, cveIds)));
    }
}
