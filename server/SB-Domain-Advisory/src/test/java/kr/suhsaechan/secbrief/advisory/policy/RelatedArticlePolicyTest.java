package kr.suhsaechan.secbrief.advisory.policy;

import static kr.suhsaechan.secbrief.advisory.policy.RelatedArticlePolicy.toCveIdList;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopic;
import org.junit.jupiter.api.Test;

/**
 * 관련 기사용 CVE ID 목록: 전용 열 + 제목의 CVE ID, 중복 제거, 없으면 빈 문자열, 겹친 CVE ID 찾기(뒤에 숫자가 이어지는 번호 제외), 같은 주제 채우기 제외 주제
 */
class RelatedArticlePolicyTest {

    @Test
    void buildsCveIdListFromColumnAndTitle() {
        assertThat(toCveIdList("CVE-2026-1111", "cve-2026-1111 and CVE-2026-22222 exploited in the wild"))
                .isEqualTo("CVE-2026-1111,CVE-2026-22222");
    }

    @Test
    void returnsEmptyListWhenArticleHasNoCve() {
        assertThat(toCveIdList(null, "Example Corp confirms data breach")).isEmpty();
    }

    @Test
    void skipsTopicFillForGeneralAndVulnerability() {
        assertThat(RelatedArticlePolicy.toTopicFillTopic(ArticleTopic.GENERAL)).isEmpty();
        assertThat(RelatedArticlePolicy.toTopicFillTopic(ArticleTopic.VULNERABILITY)).isEmpty();
        assertThat(RelatedArticlePolicy.toTopicFillTopic(null)).isEmpty();
        assertThat(RelatedArticlePolicy.toTopicFillTopic(ArticleTopic.RANSOMWARE)).isEqualTo("RANSOMWARE");
    }

    @Test
    void findsSharedCveIdInColumnOrTitleButNotLongerNumber() {
        List<String> cveIds = RelatedArticlePolicy.findCveIds("CVE-2026-1111", "CVE-2026-2222 and cve-2026-1111");

        assertThat(cveIds).containsExactly("CVE-2026-1111", "CVE-2026-2222");
        assertThat(RelatedArticlePolicy.findSharedCveId(cveIds, null, "KISA: cve-2026-2222 조치 안내")).isEqualTo("CVE-2026-2222");
        assertThat(RelatedArticlePolicy.findSharedCveId(cveIds, "CVE-2026-1111", "제목")).isEqualTo("CVE-2026-1111");
        assertThat(RelatedArticlePolicy.findSharedCveId(cveIds, null, "CVE-2026-11112 다른 번호")).isNull();
    }
}
