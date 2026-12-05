package kr.suhsaechan.secbrief.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.account.PushDeviceUnlinkRequest;
import kr.suhsaechan.secbrief.application.account.PushDeviceUnlinkService;
import kr.suhsaechan.secbrief.web.auth.PushDeviceUnlinkRateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 푸시 기기 계정 연결 해제 API (인증 없음, 해제 키 필요)
 */
@RestController
@RequiredArgsConstructor
public class PushDeviceUnlinkController {

    private final PushDeviceUnlinkRateLimiter pushDeviceUnlinkRateLimiter;
    private final PushDeviceUnlinkService pushDeviceUnlinkService;

    @PostMapping("/api/v1/push-devices/unlink")
    public ResponseEntity<Void> unlink(@Valid @RequestBody PushDeviceUnlinkRequest request, HttpServletRequest servletRequest) {
        pushDeviceUnlinkRateLimiter.requireAllowed(servletRequest.getRemoteAddr());
        pushDeviceUnlinkService.unlink(request);
        return ResponseEntity.noContent().build();
    }
}
