package kr.suhsaechan.secbrief.application.paper;

import kr.suhsaechan.secbrief.application.account.SignedInAccountFinder;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicQueryService;
import kr.suhsaechan.secbrief.member.dto.PaperDigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.PaperDigestSettingsResponse;
import kr.suhsaechan.secbrief.member.service.PushDevicePaperDigestService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 논문 묶음 알림 설정 (#193): 요청 분야 중 보이는 분야만 남김 > 기기 설정 저장
 */
@Service
@RequiredArgsConstructor
public class PaperDigestSettingsService {

    private final PaperTopicQueryService paperTopicQueryService;
    private final PushDevicePaperDigestService pushDevicePaperDigestService;
    private final SignedInAccountFinder signedInAccountFinder;

    public PaperDigestSettingsResponse updatePaperDigest(PaperDigestSettingsRequest request, SignedInUser signedInUser) {
        Set<String> visibleTopicCodes = paperTopicQueryService.retainVisibleTopicCodes(
                request.topicCodes() == null ? Set.of() : request.topicCodes());
        return pushDevicePaperDigestService.updatePaperDigest(request, visibleTopicCodes,
                signedInAccountFinder.findAccountId(signedInUser));
    }
}
