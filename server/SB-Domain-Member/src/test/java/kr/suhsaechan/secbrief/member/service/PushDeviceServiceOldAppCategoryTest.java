package kr.suhsaechan.secbrief.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 이전 앱(관심 기술 값 없음)이 세 종류를 모두 보낸 등록: 그 밖의 고위험만 끄고 저장 (#124)
 * 일부만 보낸 이전 앱, 관심 기술 값을 보낸 새 앱은 보낸 그대로
 */
class PushDeviceServiceOldAppCategoryTest {

    private static final String PUSH_TOKEN = "ExponentPushToken[old-app-categories]";
    private static final Set<AlertCategory> ALL_DEVICE_TOGGLE_CATEGORIES =
            EnumSet.of(AlertCategory.KISA_URGENT, AlertCategory.KEV, AlertCategory.CRITICAL_CVE);

    private final PushDeviceRepository pushDeviceRepository = mock(PushDeviceRepository.class);
    private final PushDeviceService pushDeviceService =
            new PushDeviceService(pushDeviceRepository, mock(AccountRepository.class), mock(PlatformTransactionManager.class));

    @Test
    void turnsOffCriticalCveWhenOldAppSendsAllThreeCategories() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.ANDROID, EnumSet.of(AlertCategory.KEV));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = pushDeviceService.register(
                new PushDeviceRegisterRequest(PUSH_TOKEN, PushPlatform.ANDROID, ALL_DEVICE_TOGGLE_CATEGORIES));

        assertThat(response.enabledAlertCategories()).containsExactlyInAnyOrder(AlertCategory.KISA_URGENT, AlertCategory.KEV);
        assertThat(existingDevice.getEnabledAlertCategories())
                .containsExactlyInAnyOrder(AlertCategory.KISA_URGENT, AlertCategory.KEV);
    }

    @Test
    void keepsCriticalCveWhenOldAppSendsOnlySomeCategories() {
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.empty());

        PushDeviceResponse response = pushDeviceService.register(new PushDeviceRegisterRequest(PUSH_TOKEN, PushPlatform.IOS,
                EnumSet.of(AlertCategory.KEV, AlertCategory.CRITICAL_CVE)));

        assertThat(response.enabledAlertCategories()).containsExactlyInAnyOrder(AlertCategory.KEV, AlertCategory.CRITICAL_CVE);
    }

    @Test
    void keepsAllThreeCategoriesWhenNewAppSendsInterests() {
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.empty());

        PushDeviceResponse response = pushDeviceService.register(new PushDeviceRegisterRequest(PUSH_TOKEN, PushPlatform.IOS,
                ALL_DEVICE_TOGGLE_CATEGORIES, null, new InterestsRequest(Set.of(), Set.of(), Set.of()), null));

        assertThat(response.enabledAlertCategories()).containsExactlyInAnyOrderElementsOf(ALL_DEVICE_TOGGLE_CATEGORIES);
    }
}
