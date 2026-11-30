package kr.suhsaechan.secbrief.advisory.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;

/**
 * 같은 사건 보도 1건 (상세 storyArticles, #163): 기사 (목록과 같은 응답, 본문 없음·원문 링크 있음), 대표인지, 묶인 이유
 */
public record StoryArticleResponse(
        ArticleResponse article,
        // boolean 은 is 접두사 그대로 JSON 이름으로 (앱 모델과 같은 이름)
        @JsonProperty("isLead") boolean isLead,
        StoryMatchReason matchReason
) {
}
