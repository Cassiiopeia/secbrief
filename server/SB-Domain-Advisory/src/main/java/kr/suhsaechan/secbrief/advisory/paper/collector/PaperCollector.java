package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;

/**
 * 논문 수집기 공통 규약 (#193): 수집 방식(FeedFormat)마다 구현체 1개, 외부 호출 > 논문 목록
 * 실패는 CustomException 으로 던짐 (호출부가 collect_run 에 남김), 설정이 빠졌으면 수집하지 않고 건너뜀
 */
public interface PaperCollector {

    /** 이 수집기가 맡는 수집 방식 (논문 출처의 feedFormat) */
    FeedFormat supportedFeedFormat();

    /**
     * 수집에 필요한 관리자 설정이 빠졌을 때 그 안내 (해요체, 예: "KCI 키가 필요해요"), 다 있으면 empty
     * 빠졌으면 호출부는 collect() 를 부르지 않고 수집 기록도 남기지 않음 (실패 반복으로 이상 감지가 울리지 않게)
     */
    default Optional<String> findMissingSetting() {
        return Optional.empty();
    }

    PaperCollectOutcome collect(PaperCollectRequest request);
}
