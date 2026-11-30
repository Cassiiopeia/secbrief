package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.util.function.Predicate;
import kr.suhsaechan.secbrief.advisory.entity.Source;

/**
 * 논문 출처 1곳 수집 요청: 출처, 수집 시작 시각(이후 등록분만, null 이면 출처 기본 범위), 지금, 이미 저장한 식별자 판정
 *
 * @param isKnownExternalId 이미 저장한 출처 식별자인지 (논문 페이지를 한 건씩 더 읽는 출처가 새 건만 읽게 함: NDSS)
 */
public record PaperCollectRequest(Source source, Instant since, Instant now, Predicate<String> isKnownExternalId) {
}
