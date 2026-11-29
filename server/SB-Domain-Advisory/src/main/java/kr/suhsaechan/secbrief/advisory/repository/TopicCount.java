package kr.suhsaechan.secbrief.advisory.repository;


/**
 * 주제별 기사 건수 (주간 동향 집계 결과)
 */
public record TopicCount(String topic, long count) {
}
