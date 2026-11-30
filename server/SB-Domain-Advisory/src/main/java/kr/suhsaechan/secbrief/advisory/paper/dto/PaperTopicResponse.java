package kr.suhsaechan.secbrief.advisory.paper.dto;

import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;

/**
 * 연구 분야 1개 (앱 분야 칩·구독 선택지): code, 이름, 순서
 */
public record PaperTopicResponse(String code, String name, int displayOrder) {

    public static PaperTopicResponse from(PaperTopic topic) {
        return new PaperTopicResponse(topic.getCode(), topic.getName(), topic.getDisplayOrder());
    }
}
