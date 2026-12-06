package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;

/**
 * GET /api/v1/me/state: 계정 상태 + 프로필 사진 주소(없으면 null) + 이번 방문으로 취소된 장기 미사용 정리 예정일 (정리 30일 전 구간에 연 경우 1번만, 아니면 null)
 */
public record MeStateResponse(InterestsResponse interests, DigestSettingsResponse digest,
                              List<SavedArticleResponse> savedArticles, List<Long> readArticleIds,
                              LocalDate cancelledDeletionOn, MeReactionCountsResponse counts,
                              @JsonProperty("isFollowedStoryAlertEnabled") boolean isFollowedStoryAlertEnabled,
                              String profileImageUrl) {

    public static MeStateResponse of(AccountStateResponse state, LocalDate cancelledDeletionOn,
                                     MeReactionCountsResponse counts, boolean isFollowedStoryAlertEnabled,
                                     String profileImageUrl) {
        return new MeStateResponse(state.interests(), state.digest(), state.savedArticles(), state.readArticleIds(),
                cancelledDeletionOn, counts, isFollowedStoryAlertEnabled, profileImageUrl);
    }
}
