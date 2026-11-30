package kr.suhsaechan.secbrief.application.notification.inbox;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperSummaryResponse;

/**
 * 논문 묶음 알림 상세 (#193, PAPER_DIGEST 만): 담은 논문 수, 남은 논문 카드 (보낸 순서, 숨기거나 지운 논문은 뺌)
 */
public record NotificationPaperDigestResponse(int paperCount, List<PaperSummaryResponse> papers) {
}
