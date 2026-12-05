package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.retention.AppOpenRecordService;
import kr.suhsaechan.secbrief.application.retention.AppOpenRequest;
import kr.suhsaechan.secbrief.application.retention.UsageEventRequest;
import kr.suhsaechan.secbrief.application.retention.UsageEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 재방문·사용 이벤트 API (인증 없음, #127): 앱 열림(서울 날짜마다 1번), 사용 이벤트 1건 — 둘 다 늘 204, 틀린 값은 세지 않음
 * 설치 id·토큰·IP 를 받지도 저장하지도 않음
 */
@RestController
@RequiredArgsConstructor
public class AppOpenController {

    private final AppOpenRecordService appOpenRecordService;
    private final UsageEventService usageEventService;

    @PostMapping("/api/v1/app-opens")
    public ResponseEntity<Void> recordAppOpen(@RequestBody(required = false) AppOpenRequest request) {
        appOpenRecordService.recordOpen(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/usage-events")
    public ResponseEntity<Void> recordUsageEvent(@RequestBody(required = false) UsageEventRequest request) {
        usageEventService.recordEvent(request);
        return ResponseEntity.noContent().build();
    }
}
