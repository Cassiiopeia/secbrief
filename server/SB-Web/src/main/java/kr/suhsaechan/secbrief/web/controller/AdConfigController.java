package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 앱 광고 설정 API (#231, 인증 없음): 광고 원격 끄기 값 (관리자 설정 AD_ENABLED)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/ads/config")
public class AdConfigController {

    private final SystemConfigService systemConfigService;

    @GetMapping
    public ApiResponse<AdConfigResponse> getAdConfig() {
        return ApiResponse.of(new AdConfigResponse(systemConfigService.getBoolean(ConfigKey.AD_ENABLED)));
    }

    /** 광고 설정 응답: isAdEnabled false 면 앱은 동의 창·광고 요청을 하지 않음 */
    public record AdConfigResponse(boolean isAdEnabled) {
    }
}
