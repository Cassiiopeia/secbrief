package kr.suhsaechan.secbrief.web.share;

import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageCounter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공유 페이지 버튼 누름 기록 (인증 없음, #129): POST /api/v1/share-events?type=OPEN_APP|STORE > 일별 건수 +1 > 204
 * 페이지가 navigator.sendBeacon 으로 부름 (본문 없음). 모르는 type 도 204 (기록만 안 함), 방문자 식별값은 받지 않음
 */
@RestController
@RequiredArgsConstructor
public class ShareLinkClickController {

    public static final String SHARE_EVENTS_PATH = "/api/v1/share-events";

    private final ApiUsageCounter apiUsageCounter;

    @PostMapping(SHARE_EVENTS_PATH)
    public ResponseEntity<Void> recordShareLinkClick(@RequestParam(required = false) String type) {
        ShareLinkClick.fromType(type).ifPresent(click -> apiUsageCounter.increment(click.getUsageGroup()));
        return ResponseEntity.noContent().build();
    }
}
