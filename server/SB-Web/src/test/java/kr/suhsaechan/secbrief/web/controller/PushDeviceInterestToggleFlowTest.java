package kr.suhsaechan.secbrief.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 관심 기술 1개 켜고 끄기 (DB, #128): 전체 설정 저장 뒤 1개 켜기·끄기가 나머지를 지키는지, 마지막을 끄면 행 삭제 + 저장값 반환,
 * 시드 카탈로그(fortinet·ivanti·network)에 없는 code 켜기 404
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PushDeviceInterestToggleFlowTest extends PostgresContainerTestSupport {

    private static final String PUSH_TOKEN = "ExponentPushToken[interest-toggle-flow]";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PushDeviceRepository pushDeviceRepository;
    @Autowired
    private NotificationRepository notificationRepository;

    @BeforeEach
    void clearDevices() {
        notificationRepository.deleteAll();
        pushDeviceRepository.deleteAll();
    }

    @Test
    void togglesOneInterestAndKeepsSavedSettings() throws Exception {
        // 전체 설정 저장 (방해 금지 켬, 바로 받기, 관심 ivanti + network)
        mockMvc.perform(put("/api/v1/push-devices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"pushToken":"%s","platform":"IOS","enabledAlertCategories":[],
                         "quietHours":{"isEnabled":true,"startTime":"23:00","endTime":"06:00","timeZone":"Asia/Seoul"},
                         "interests":{"productCodes":["ivanti"],"fieldCodes":["network"],"ecosystemCodes":[]},
                         "digest":{"deliveryMode":"IMMEDIATE","digestTime":"07:30"}}""".formatted(PUSH_TOKEN)))
                .andExpect(status().isOk());

        // 1개 켜기: 나머지 그대로
        putInterest("PRODUCT", "fortinet", true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interests.productCodes.length()").value(2))
                .andExpect(jsonPath("$.data.interests.productCodes[0]").value("fortinet"))
                .andExpect(jsonPath("$.data.interests.productCodes[1]").value("ivanti"))
                .andExpect(jsonPath("$.data.interests.fieldCodes[0]").value("network"))
                .andExpect(jsonPath("$.data.quietHours.isEnabled").value(true))
                .andExpect(jsonPath("$.data.digest.deliveryMode").value("IMMEDIATE"));

        // 하나씩 끄기: 마지막을 끄면 행 삭제, 응답은 지운 행의 방해 금지 시간·받는 방식
        putInterest("PRODUCT", "fortinet", false).andExpect(status().isOk());
        putInterest("PRODUCT", "ivanti", false).andExpect(status().isOk());
        assertThat(pushDeviceRepository.findByPushToken(PUSH_TOKEN)).isPresent();
        putInterest("FIELD", "network", false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabledAlertCategories").isEmpty())
                .andExpect(jsonPath("$.data.interests.productCodes").isEmpty())
                .andExpect(jsonPath("$.data.interests.fieldCodes").isEmpty())
                .andExpect(jsonPath("$.data.quietHours.startTime").value("23:00"))
                .andExpect(jsonPath("$.data.digest.digestTime").value("07:30"));
        assertThat(pushDeviceRepository.findByPushToken(PUSH_TOKEN)).isEmpty();
    }

    @Test
    void createsDeviceOnFirstToggleAndRejectsUnknownCode() throws Exception {
        putInterest("PRODUCT", "removed-product", true)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("INTEREST_TAG_NOT_FOUND"));
        // 없는 기기 끄기는 행을 만들지 않음 (없는 code 도 받음)
        putInterest("PRODUCT", "removed-product", false).andExpect(status().isOk());
        assertThat(pushDeviceRepository.findByPushToken(PUSH_TOKEN)).isEmpty();

        putInterest("ECOSYSTEM", "npm", true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interests.ecosystemCodes[0]").value("npm"))
                .andExpect(jsonPath("$.data.digest.deliveryMode").value("DIGEST"));
        assertThat(pushDeviceRepository.findByPushToken(PUSH_TOKEN)).isPresent();
    }

    private ResultActions putInterest(String kind, String code, boolean isSubscribed) throws Exception {
        return mockMvc.perform(put("/api/v1/push-devices/interest").contentType(MediaType.APPLICATION_JSON).content("""
                {"pushToken":"%s","platform":"ANDROID","kind":"%s","code":"%s","isSubscribed":%s}"""
                .formatted(PUSH_TOKEN, kind, code, isSubscribed)));
    }
}
