package kr.suhsaechan.secbrief.web.share;

import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공유 페이지 버튼 누름 기록 (인증 없음, #129): POST SharePaths.SHARE_EVENTS?type=OPEN_APP|STORE > 일별 건수 +1 > 204
 * 공유 화면(share-page.html)이 data-share-event 값으로 sendBeacon (본문 없음). 모르는 type 도 204 (기록만 안 함)
 */
@RestController
@RequiredArgsConstructor
public class ShareLinkClickController {

    private final ApiUsageCounter apiUsageCounter;

    @PostMapping(SharePaths.SHARE_EVENTS)
    public ResponseEntity<Void> recordShareLinkClick(@RequestParam(required = false) String type) {
        ShareLinkClick.fromType(type).ifPresent(click -> apiUsageCounter.increment(click.getUsageGroup()));
        return ResponseEntity.noContent().build();
    }
}
