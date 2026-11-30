package kr.suhsaechan.secbrief.advisory.paper;

/**
 * 분야별 논문 수 (집계 조회 결과, 분야 없는 논문은 topicCode null)
 */
public interface PaperTopicCount {

    String getTopicCode();

    long getPaperCount();
}
