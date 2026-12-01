package kr.suhsaechan.secbrief.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.web.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 광고 설정 API JSON: {data: {isAdEnabled}} (인증 없음), 기본값 꺼짐
 */
@WebMvcTest(AdConfigController.class)
@Import(WebSecurityTestConfig.class)
class AdConfigControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private SystemConfigService systemConfigService;

    @Test
    void returnsAdEnabledFlag() throws Exception {
        given(systemConfigService.getBoolean(ConfigKey.AD_ENABLED)).willReturn(true);

        mockMvc.perform(get("/api/v1/ads/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isAdEnabled").value(true));
    }

    @Test
    void adIsOffByDefault() {
        assertThat(ConfigKey.AD_ENABLED.getDefaultValue()).isEqualTo("false");
    }
}
