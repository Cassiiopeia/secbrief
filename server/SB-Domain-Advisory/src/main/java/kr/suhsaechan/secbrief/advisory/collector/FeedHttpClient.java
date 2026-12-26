package kr.suhsaechan.secbrief.advisory.collector;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 출처 호출 공통: GET > 응답 본문 바이트 (인코딩 해석은 파서가 함), 조건부 GET > 변경 없음 또는 본문 + 새 검증값
 * 2xx 가 아니거나 연결 실패면 EXTERNAL_API_ERROR, 주소가 여러 개면 연결 실패 시 다음 주소로 (IPv4 먼저: secbrief.feed-http.prefer-ipv4)
 */
@Slf4j
@Component
public class FeedHttpClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(20);
    // 출처 운영자가 누구인지 알 수 있게 지원 페이지 주소를 함께 보냄
    public static final String USER_AGENT = "secbrief-collector/1.0 (+https://cassiiopeia.github.io/secbrief/support.html)";

    // 출처 주소의 IPv4 를 먼저 시도 (운영 설정 secbrief.feed-http.prefer-ipv4, 로컬 도구 --prefer-ipv4 의 기본값)
    public static final boolean SHOULD_PREFER_IPV4_BY_DEFAULT = true;

    // 2xx 가 아닌 응답의 실패 상세 앞머리 (뒤에 응답 코드 3자리: 수집 기록 http_status 로 읽음, #167)
    private static final String STATUS_DETAIL_PREFIX = "status=";
    private static final Pattern STATUS_DETAIL_PATTERN = Pattern.compile(STATUS_DETAIL_PREFIX + "(\\d{3})");

    // 거절 응답 로그에 남기는 본문 앞부분·헤더 값 길이 (바이트·글자)
    private static final int LOGGED_TEXT_LENGTH = 200;
    // 출처 응답 본문 상한 (32MB): 가장 큰 NVD 한 페이지보다 넉넉히, 그 이상은 메모리 보호를 위해 실패
    static final int MAXIMUM_BODY_BYTES = 32 * 1024 * 1024;
    // NVD 가 거절 이유를 담는 응답 헤더
    private static final String REASON_HEADER_NAME = "message";
    // 다음 쪽 주소 (Link: <주소>; rel="next")
    private static final Pattern NEXT_LINK_PATTERN = Pattern.compile("<([^>]+)>\\s*;\\s*rel=\"next\"");

    private final RestClient restClient;

    @Autowired
    public FeedHttpClient(@Value("${secbrief.feed-http.prefer-ipv4}") boolean shouldPreferIpv4) {
        this(new FeedHostAddressResolver(shouldPreferIpv4));
    }

    // 조회 결과를 정해 두는 테스트용
    FeedHttpClient(FeedHostAddressResolver hostAddressResolver) {
        this.restClient = RestClient.builder()
                .requestFactory(new HttpComponentsClientHttpRequestFactory(toHttpClient(hostAddressResolver)))
                .defaultHeader("User-Agent", USER_AGENT)
                .build();
    }

    // 연결 제한은 주소마다, 읽기 제한은 본문을 받는 중에도 적용 (멈춘 응답이 스케줄러 스레드를 붙잡지 않게)
    // 자동 재요청 끔 (503·429 를 그 자리에서 다시 부르지 않음: 다음 수집 주기에 다시), 쿠키 저장 안 함
    private static CloseableHttpClient toHttpClient(DnsResolver hostAddressResolver) {
        ConnectionConfig connectionConfig = ConnectionConfig.custom()
                .setConnectTimeout(Timeout.of(CONNECT_TIMEOUT))
                .setSocketTimeout(Timeout.of(READ_TIMEOUT))
                .build();
        return HttpClients.custom()
                .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                        .setDnsResolver(hostAddressResolver)
                        .setDefaultConnectionConfig(connectionConfig)
                        .build())
                .setDefaultRequestConfig(RequestConfig.custom().setResponseTimeout(Timeout.of(READ_TIMEOUT)).build())
                .disableAutomaticRetries()
                .disableCookieManagement()
                .build();
    }

    public byte[] fetch(String url) {
        return fetch(url, Map.of());
    }

    /**
     * extraHeaders: 출처별 추가 헤더 (예: Accept)
     * url 은 호출부가 인코딩을 마친 값 (URI 로 넘겨 RestClient 가 다시 인코딩하지 않게 함)
     */
    public byte[] fetch(String url, Map<String, String> extraHeaders) {
        return exchange(url, extraHeaders, FeedValidators.NONE).body();
    }

    /** 쪽 나눔 응답 GET: 본문 + 다음 쪽 주소 */
    public FeedFetchResult fetchPage(String url, Map<String, String> extraHeaders) {
        return exchange(url, extraHeaders, FeedValidators.NONE);
    }

    /**
     * 조건부 GET: 이전 검증값을 If-None-Match / If-Modified-Since 로 보냄 > 304 면 변경 없음, 200 이면 본문 + 새 검증값
     * 한 주소를 통째로 받는 출처용 (RSS, KEV), 이전 검증값이 없으면 일반 GET 과 같음
     */
    public FeedFetchResult fetchIfChanged(String url, FeedValidators previousValidators) {
        return exchange(url, Map.of(), previousValidators);
    }

    private FeedFetchResult exchange(String url, Map<String, String> extraHeaders, FeedValidators previousValidators) {
        try {
            return restClient.get()
                    .uri(URI.create(url))
                    .headers(headers -> {
                        extraHeaders.forEach(headers::set);
                        setConditionalHeaders(headers, previousValidators);
                    })
                    .exchange((request, response) -> {
                        FeedValidators responseValidators = toValidators(response.getHeaders());
                        // 304 는 검증값을 보낸 요청에서만 정상 응답 (본문 없음)
                        if (response.getStatusCode().value() == HttpStatus.NOT_MODIFIED.value()
                                && previousValidators.hasAnyValidator()) {
                            return FeedFetchResult.notModified(
                                    responseValidators.hasAnyValidator() ? responseValidators : previousValidators);
                        }
                        // 2xx 가 아니면 이유 헤더·본문 앞부분은 로그에만, 실패 상세는 상태 코드만
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            log.warn("[feed http] failed {} : host={}, message={}, body={}",
                                    response.getStatusCode().value(), URI.create(url).getHost(),
                                    toLogValue(response.getHeaders().getFirst(REASON_HEADER_NAME)),
                                    toLogValue(readBodyHead(response.getBody())));
                            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR,
                                    STATUS_DETAIL_PREFIX + response.getStatusCode().value());
                        }
                        return FeedFetchResult.modified(readLimitedBody(response.getBody()), responseValidators,
                                toNextPageUrl(response.getHeaders().getFirst(HttpHeaders.LINK)));
                    });
        } catch (IllegalArgumentException exception) {
            // 주소 형식 오류 (출처 설정 문제): 연결 실패와 같은 코드로 기록
            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR, "invalid url");
        } catch (RestClientException exception) {
            // 연결 실패·시간 초과: 원인 종류만 남김 (URL 은 기록하지 않음)
            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR,
                    "unreachable : " + exception.getMostSpecificCause().getClass().getSimpleName());
        }
    }

    /**
     * 실패 메시지 > 출처 응답 코드 ("status=503" 이 들어 있으면 503, 연결 실패·형식 오류는 null)
     */
    public static Integer findHttpStatusInFailureMessage(String failureMessage) {
        if (failureMessage == null) {
            return null;
        }
        Matcher matcher = STATUS_DETAIL_PATTERN.matcher(failureMessage);
        return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
    }

    static String toNextPageUrl(String linkHeader) {
        if (linkHeader == null) {
            return null;
        }
        Matcher matcher = NEXT_LINK_PATTERN.matcher(linkHeader);
        return matcher.find() ? matcher.group(1) : null;
    }

    // 상한보다 1바이트 더 읽어 초과 판정
    private static byte[] readLimitedBody(InputStream body) throws IOException {
        byte[] bodyBytes = body.readNBytes(MAXIMUM_BODY_BYTES + 1);
        if (bodyBytes.length > MAXIMUM_BODY_BYTES) {
            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR, "response too large");
        }
        return bodyBytes;
    }

    // 본문 앞부분 (읽기 실패는 null)
    private static String readBodyHead(InputStream body) {
        try {
            return new String(body.readNBytes(LOGGED_TEXT_LENGTH), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return null;
        }
    }

    // 로그용 값 정리 (제어문자·비ASCII > ?, 200자 제한, 없으면 -)
    static String toLogValue(String externalText) {
        if (externalText == null || externalText.isBlank()) {
            return "-";
        }
        String sanitizedText = externalText.replaceAll("[^\\x20-\\x7E]", "?");
        return sanitizedText.substring(0, Math.min(sanitizedText.length(), LOGGED_TEXT_LENGTH));
    }

    private static void setConditionalHeaders(HttpHeaders headers, FeedValidators previousValidators) {
        if (previousValidators.etag() != null) {
            headers.set(HttpHeaders.IF_NONE_MATCH, previousValidators.etag());
        }
        if (previousValidators.lastModified() != null) {
            headers.set(HttpHeaders.IF_MODIFIED_SINCE, previousValidators.lastModified());
        }
    }

    // 응답 헤더 값 그대로 (날짜로 해석하지 않음: 출처가 준 문자열을 그대로 돌려보내야 일치)
    private static FeedValidators toValidators(HttpHeaders responseHeaders) {
        return new FeedValidators(responseHeaders.getFirst(HttpHeaders.ETAG),
                responseHeaders.getFirst(HttpHeaders.LAST_MODIFIED));
    }
}
