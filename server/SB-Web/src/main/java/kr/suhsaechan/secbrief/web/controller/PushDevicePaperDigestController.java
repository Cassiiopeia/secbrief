package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.paper.PaperDigestSettingsService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.member.dto.PaperDigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.PaperDigestSettingsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 논문 묶음 알림 설정 API (인증 선택: 계정 연결 기기는 그 계정의 로그인 요청만 바꿈, #193): 주기·구독 분야·요일·시각 (다른 알림 설정은 그대로)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/push-devices/paper-digest")
public class PushDevicePaperDigestController {

    private final PaperDigestSettingsService paperDigestSettingsService;

    @PutMapping
    public ApiResponse<PaperDigestSettingsResponse> updatePaperDigest(
            @SignedInFirebaseUser(isRequired = false) SignedInUser signedInUser,
            @Valid @RequestBody PaperDigestSettingsRequest request) {
        return ApiResponse.of(paperDigestSettingsService.updatePaperDigest(request, signedInUser));
    }
}
