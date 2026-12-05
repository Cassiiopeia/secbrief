package kr.suhsaechan.secbrief.application.reaction;

import java.util.List;

/**
 * 누른 기사 조회 요청: 설치 id + 기사 번호 (최대 50개)
 */
public record ArticleLikeStateRequest(String installationId, List<Long> articleIds) {
}
