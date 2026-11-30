package kr.suhsaechan.secbrief.advisory.paper.dto;

import java.util.List;

/**
 * 보이는 연구 분야 전체 (순서대로)
 */
public record PaperTopicsResponse(List<PaperTopicResponse> topics) {
}
