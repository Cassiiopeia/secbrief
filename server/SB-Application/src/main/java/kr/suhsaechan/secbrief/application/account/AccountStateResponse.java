package kr.suhsaechan.secbrief.application.account;

import java.util.List;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;

/**
 * 계정 상태 (로그인 mergedState): 관심 기술, 받는 방식, 저장한 소식(최신 저장순), 읽은 소식(최근순) — 앱은 이 값으로 기기 사본을 덮어씀
 */
public record AccountStateResponse(InterestsResponse interests, DigestSettingsResponse digest,
                                   List<SavedArticleResponse> savedArticles, List<Long> readArticleIds) {
}
