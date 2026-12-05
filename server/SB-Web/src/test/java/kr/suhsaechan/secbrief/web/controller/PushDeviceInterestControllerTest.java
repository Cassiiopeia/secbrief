package kr.suhsaechan.secbrief.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalTime;
import java.util.List;
import kr.suhsaechan.secbrief.application.notification.settings.AlertInterestToggleService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestToggleRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.dto.QuietHoursResponse;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.web.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 관심 기술 1개 켜고 끄기 API (#128): {data} 응답 모양(PUT /api/v1/push-devices 와 같음), 필수값·형식 검증(VALIDATION_ERROR),
 * 모르는 종류(MESSAGE_NOT_READABLE), 카탈로그에 없는 code 켜기(INTEREST_TAG_NOT_FOUND 404)
 */
@WebMvcTest(PushDeviceInterestController.class)
@Import(WebSecurityTestConfig.class)
class PushDeviceInterestControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private AlertInterestToggleService alertInterestToggleService;

    @Test
    void togglesInterestAndReturnsFullSavedSettings() throws Exception {
        given(alertInterestToggleService.toggleInterest(any(), any())).willReturn(new PushDeviceResponse(List.of(AlertCategory.KEV),
                QuietHoursResponse.from(QuietHours.disabledByDefault()),
                new InterestsResponse(List.of("fortinet", "ivanti"), List.of("network"), List.of()),
                new DigestSettingsResponse(AlertDeliveryMode.DIGEST, LocalTime.of(8, 0))));

        putInterest("""
                {"pushToken":"ExponentPushToken[abc-123]","platform":"IOS","kind":"PRODUCT","code":"fortinet","isSubscribed":true}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabledAlertCategories[0]").value("KEV"))
                .andExpect(jsonPath("$.data.quietHours.isEnabled").value(false))
                .andExpect(jsonPath("$.data.interests.productCodes[0]").value("fortinet"))
                .andExpect(jsonPath("$.data.interests.productCodes[1]").value("ivanti"))
                .andExpect(jsonPath("$.data.interests.fieldCodes[0]").value("network"))
                .andExpect(jsonPath("$.data.interests.ecosystemCodes").isEmpty())
                .andExpect(jsonPath("$.data.digest.deliveryMode").value("DIGEST"))
                .andExpect(jsonPath("$.data.digest.digestTime").value("08:00"));
        ArgumentCaptor<InterestToggleRequest> request = ArgumentCaptor.forClass(InterestToggleRequest.class);
        verify(alertInterestToggleService).toggleInterest(request.capture(), any());
        assertThat(request.getValue().kind()).isEqualTo(InterestKind.PRODUCT);
        assertThat(request.getValue().isSubscribed()).isTrue();
    }

    @Test
    void returnsUnregisteredShapeWhenTurnedOff() throws Exception {
        given(alertInterestToggleService.toggleInterest(any(), any())).willReturn(
                PushDeviceResponse.unregistered(QuietHours.disabledByDefault(), DigestSettingsResponse.defaultSettings()));

        putInterest("""
                {"pushToken":"ExpoPushToken[abc]","platform":"ANDROID","kind":"FIELD","code":"network","isSubscribed":false}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabledAlertCategories").isEmpty())
                .andExpect(jsonPath("$.data.interests.fieldCodes").isEmpty())
                .andExpect(jsonPath("$.data.quietHours.startTime").value("22:00"));
    }

    @Test
    void rejectsMalformedPushToken() throws Exception {
        putInterest("""
                {"pushToken":"not-a-token","platform":"IOS","kind":"PRODUCT","code":"fortinet","isSubscribed":true}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verify(alertInterestToggleService, never()).toggleInterest(any(), any());
    }

    @Test
    void rejectsMalformedCode() throws Exception {
        // 대문자·공백은 code 모양이 아님
        putInterest("""
                {"pushToken":"ExponentPushToken[abc]","platform":"IOS","kind":"PRODUCT","code":"Forti Net","isSubscribed":true}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verify(alertInterestToggleService, never()).toggleInterest(any(), any());
    }

    @Test
    void rejectsMissingRequiredValues() throws Exception {
        // isSubscribed 빠짐 / platform·kind 빠짐
        putInterest("""
                {"pushToken":"ExponentPushToken[abc]","platform":"IOS","kind":"PRODUCT","code":"fortinet"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        putInterest("""
                {"pushToken":"ExponentPushToken[abc]","code":"fortinet","isSubscribed":true}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verify(alertInterestToggleService, never()).toggleInterest(any(), any());
    }

    @Test
    void rejectsUnknownKind() throws Exception {
        putInterest("""
                {"pushToken":"ExponentPushToken[abc]","platform":"IOS","kind":"PRODUCT_GROUP","code":"vpn","isSubscribed":true}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MESSAGE_NOT_READABLE"));
    }

    @Test
    void returnsNotFoundForCodeMissingFromCatalog() throws Exception {
        given(alertInterestToggleService.toggleInterest(any(), any())).willThrow(new CustomException(ErrorCode.INTEREST_TAG_NOT_FOUND));

        putInterest("""
                {"pushToken":"ExponentPushToken[abc]","platform":"IOS","kind":"PRODUCT","code":"removed-product","isSubscribed":true}""")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("INTEREST_TAG_NOT_FOUND"));
    }

    private ResultActions putInterest(String requestJson) throws Exception {
        return mockMvc.perform(put("/api/v1/push-devices/interest").contentType(MediaType.APPLICATION_JSON).content(requestJson));
    }
}
