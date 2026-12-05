package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.notification.settings.AlertInterestToggleService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.member.dto.InterestToggleRequest;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관심 기술 1개 켜고 끄기 API (인증 선택: 계정 연결 기기는 그 계정의 로그인 요청만 바꿈, #128): 보고 있는 화면의 "알림 받기" 버튼, 응답은 PUT /api/v1/push-devices 와 같은 모양
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/push-devices/interest")
public class PushDeviceInterestController {

    private final AlertInterestToggleService alertInterestToggleService;

    @PutMapping
    public ApiResponse<PushDeviceResponse> toggleInterest(
            @SignedInFirebaseUser(isRequired = false) SignedInUser signedInUser,
            @Valid @RequestBody InterestToggleRequest request) {
        return ApiResponse.of(alertInterestToggleService.toggleInterest(request, signedInUser));
    }
}
