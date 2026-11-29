package kr.suhsaechan.secbrief.advisory.policy;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopic;

/**
 * 관련 기사 기준 값: 최대 건수, 조회 기간, 기사가 다루는 CVE ID 찾기, 흔한 키워드·주제 거르기 (조회 SQL 은 ArticleRepository.findRelatedArticleIds)
 * CVE ID 목록은 대응 모아보기도 같이 씀 (상대 기사 쪽 CVE ID 는 DB article_cve, V0.10.5)
 */
public final class RelatedArticlePolicy {

    // 상세 화면 아래에 보여 줄 관련 기사 수
    public static final int MAXIMUM_RELATED_ARTICLE_COUNT = 6;
    // 이 기간 안에 게시된 기사만 관련 기사로 (오래된 소식은 지금 볼 이슈가 아님)
    public static final Duration RELATED_ARTICLE_LOOKBACK = Duration.ofDays(30);
    // 제목에서 읽는 CVE ID 수 상한 (여러 CVE 를 묶은 공지)
    private static final int MAXIMUM_CVE_ID_COUNT = 5;
    private static final Pattern CVE_ID = Pattern.compile("CVE-\\d{4}-\\d{4,7}", Pattern.CASE_INSENSITIVE);
    // 조회 SQL 에 넘기는 CVE ID 목록 구분자 (SQL string_to_array 와 같은 값)
    private static final String CVE_ID_LIST_DELIMITER = ",";
    // 흔한 키워드: 조회 기간 기사 수의 3%(최소 20건) 이상에 붙은 키워드("취약점", "보안 업데이트" 등)는 겹쳐도 관련으로 보지 않음 (#136)
    public static final double GENERIC_KEYWORD_ARTICLE_RATIO = 0.03;
    public static final int GENERIC_KEYWORD_MINIMUM_ARTICLE_COUNT = 20;
    // 같은 주제만으로 채우지 않는 주제 2개: GENERAL(분류 전·그 밖), VULNERABILITY(기사 대부분이라 무관한 최신 취약점이 채워짐, #136)
    private static final Set<ArticleTopic> TOPIC_FILL_EXCLUDED_TOPICS = Set.of(ArticleTopic.GENERAL, ArticleTopic.VULNERABILITY);

    private RelatedArticlePolicy() {
    }

    /**
     * 기사의 CVE ID > 조회 SQL 에 넘길 쉼표 목록 (CVE 가 없으면 빈 문자열), 예: CVE-2026-1111,CVE-2026-2222
     */
    public static String toCveIdList(String cveId, String title) {
        return String.join(CVE_ID_LIST_DELIMITER, findCveIds(cveId, title));
    }

    /**
     * 기사 주제 > 같은 주제로 채울 때 쓸 주제 이름 (채우지 않는 주제면 빈 문자열)
     */
    public static String toTopicFillTopic(ArticleTopic topic) {
        return topic == null || TOPIC_FILL_EXCLUDED_TOPICS.contains(topic) ? "" : topic.name();
    }

    /**
     * 기사의 CVE ID (전용 열 먼저 > 제목에 적힌 순서, 대문자, 중복 제거, 최대 5개)
     */
    public static List<String> findCveIds(String cveId, String title) {
        Set<String> cveIds = new LinkedHashSet<>();
        Matcher matcher = CVE_ID.matcher((cveId == null ? "" : cveId) + " " + (title == null ? "" : title));
        while (matcher.find() && cveIds.size() < MAXIMUM_CVE_ID_COUNT) {
            cveIds.add(matcher.group().toUpperCase(Locale.ROOT));
        }
        return List.copyOf(cveIds);
    }

    /**
     * 다른 기사(CVE ID 열 + 제목)에 적힌 내 CVE ID 중 첫 번째 (없으면 null): 대응 모아보기의 "같은 CVE" 표시용
     * 뒤에 숫자가 이어지는 다른 번호는 일치로 보지 않음 (CVE-2026-1111 <-> CVE-2026-11112)
     */
    public static String findSharedCveId(List<String> cveIds, String otherCveId, String otherTitle) {
        String otherText = ((otherCveId == null ? "" : otherCveId) + " " + (otherTitle == null ? "" : otherTitle))
                .toUpperCase(Locale.ROOT);
        return cveIds.stream()
                .filter(cveId -> Pattern.compile(Pattern.quote(cveId) + "(?!\\d)").matcher(otherText).find())
                .findFirst()
                .orElse(null);
    }
}
