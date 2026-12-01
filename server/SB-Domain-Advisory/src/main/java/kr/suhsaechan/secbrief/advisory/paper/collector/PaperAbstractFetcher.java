package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;

/**
 * 저장된 논문 1건의 초록 다시 받기 규약 (#221): 수집 방식(FeedFormat)마다 구현체 1개
 * 초록 없음 논문 채우기·관리자 다시 요약이 씀, 못 찾으면 empty, 요청 실패는 CustomException
 */
public interface PaperAbstractFetcher {

    /** 맡는 수집 방식 (논문 출처의 feedFormat) */
    FeedFormat supportedFeedFormat();

    /** 초록 평문 (태그 제거·공백 정리 끝난 값, 못 찾으면 empty) */
    Optional<String> fetchAbstractText(PaperAbstractFetchTarget target);
}
