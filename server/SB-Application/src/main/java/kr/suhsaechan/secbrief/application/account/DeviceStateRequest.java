package kr.suhsaechan.secbrief.application.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;

/**
 * 로그인 때 기기 상태: 관심 기술, 받는 방식, 저장한 소식, 읽은 소식(앞이 최근) — 모두 선택
 * 개수 상한은 기기 한도(저장 300·읽음 500)보다 넉넉히 받고 합칠 때 자름
 */
public record DeviceStateRequest(
        @Valid InterestsRequest interests,
        @Valid DigestSettingsRequest digest,
        @Size(max = MAXIMUM_REQUEST_ITEM_COUNT, message = "저장한 소식이 너무 많아요.") List<SavedArticleRequest> savedArticles,
        @Size(max = MAXIMUM_REQUEST_ITEM_COUNT, message = "읽은 소식이 너무 많아요.") List<Long> readArticleIds
) {

    static final int MAXIMUM_REQUEST_ITEM_COUNT = 1000;
}
