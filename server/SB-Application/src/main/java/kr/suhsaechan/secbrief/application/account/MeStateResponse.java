package kr.suhsaechan.secbrief.application.account;

import java.time.LocalDate;
import java.util.List;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;

/**
 * GET /api/v1/me/state: 계정 상태 + 장기 미사용 삭제 예정일 (안내할 때 1번만, 아니면 null)
 */
public record MeStateResponse(InterestsResponse interests, DigestSettingsResponse digest,
                              List<SavedArticleResponse> savedArticles, List<Long> readArticleIds,
                              LocalDate deletionScheduledOn) {

    public static MeStateResponse of(AccountStateResponse state, LocalDate deletionScheduledOn) {
        return new MeStateResponse(state.interests(), state.digest(), state.savedArticles(), state.readArticleIds(),
                deletionScheduledOn);
    }
}
