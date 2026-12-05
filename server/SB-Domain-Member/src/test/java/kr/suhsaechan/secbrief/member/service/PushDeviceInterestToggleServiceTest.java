package kr.suhsaechan.secbrief.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestToggleRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.dto.QuietHoursResponse;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 관심 기술 1개 켜고 끄기 (#128): 나머지 관심 기술 유지, 없는 기기는 켤 때만 만듦, 받을 알림이 없으면 삭제 + 지운 행의 값 반환
 */
class PushDeviceInterestToggleServiceTest {

    private static final String PUSH_TOKEN = "ExponentPushToken[interest-toggle]";
    private static final String TIME_ZONE = "Asia/Seoul";

    private final PushDeviceRepository pushDeviceRepository = mock(PushDeviceRepository.class);
    // 트랜잭션은 가짜 관리자 (getTransaction 이 null 상태를 돌려줘도 TransactionTemplate 은 그대로 실행)
    private final PushDeviceInterestToggleService toggleService =
            new PushDeviceInterestToggleService(pushDeviceRepository, mock(AccountRepository.class), mock(PlatformTransactionManager.class));

    @Test
    void addsInterestToExistingDeviceAndKeepsOtherSettings() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.IOS, EnumSet.of(AlertCategory.KEV));
        existingDevice.updateInterests(new AlertInterests(Set.of("ivanti"), Set.of("network"), Set.of()));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", true), null);

        assertThat(response.enabledAlertCategories()).containsExactly(AlertCategory.KEV);
        assertThat(response.interests()).isEqualTo(new InterestsResponse(List.of("fortinet", "ivanti"), List.of("network"), List.of()));
        assertThat(existingDevice.getPlatform()).isEqualTo(PushPlatform.ANDROID);
        verify(pushDeviceRepository, never()).saveAndFlush(any());
    }

    @Test
    void addingSameInterestTwiceIsIdempotent() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.IOS, EnumSet.noneOf(AlertCategory.class));
        existingDevice.updateInterests(new AlertInterests(Set.of("fortinet"), Set.of(), Set.of()));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", true), null);

        assertThat(response.interests().productCodes()).containsExactly("fortinet");
        assertThat(existingDevice.getInterests()).hasSize(1);
    }

    @Test
    void createsDeviceWithOneInterestWhenMissing() {
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.empty());

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.ECOSYSTEM, "npm", true), null);

        ArgumentCaptor<PushDevice> savedDevice = ArgumentCaptor.forClass(PushDevice.class);
        verify(pushDeviceRepository).saveAndFlush(savedDevice.capture());
        assertThat(savedDevice.getValue().getPushToken()).isEqualTo(PUSH_TOKEN);
        assertThat(savedDevice.getValue().getPlatform()).isEqualTo(PushPlatform.ANDROID);
        assertThat(response.enabledAlertCategories()).isEmpty();
        assertThat(response.interests()).isEqualTo(new InterestsResponse(List.of(), List.of(), List.of("npm")));
        assertThat(response.quietHours()).isEqualTo(QuietHoursResponse.from(QuietHours.disabledByDefault()));
        assertThat(response.digest()).isEqualTo(DigestSettingsResponse.defaultSettings());
    }

    @Test
    void retriesOnceWhenConcurrentFirstCreationCollides() {
        PushDevice createdByOtherRequest = PushDevice.create(PUSH_TOKEN, PushPlatform.ANDROID, EnumSet.noneOf(AlertCategory.class));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN))
                .willReturn(Optional.empty())
                .willReturn(Optional.of(createdByOtherRequest));
        given(pushDeviceRepository.saveAndFlush(any())).willThrow(new DataIntegrityViolationException("duplicate push_token"));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", true), null);

        assertThat(response.interests().productCodes()).containsExactly("fortinet");
    }

    @Test
    void removesInterestAndKeepsOthers() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.ANDROID, EnumSet.noneOf(AlertCategory.class));
        existingDevice.updateInterests(new AlertInterests(Set.of("fortinet", "ivanti"), Set.of(), Set.of()));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", false), null);

        assertThat(response.interests().productCodes()).containsExactly("ivanti");
        verify(pushDeviceRepository, never()).delete(any());
    }

    @Test
    void deletesDeviceWhenLastInterestIsRemovedAndReturnsKeptSettings() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.IOS, EnumSet.noneOf(AlertCategory.class));
        existingDevice.updateInterests(new AlertInterests(Set.of(), Set.of("network"), Set.of()));
        existingDevice.updateQuietHours(new QuietHours(true, LocalTime.of(23, 0), LocalTime.of(6, 0), TIME_ZONE));
        existingDevice.updateDigestSettings(AlertDeliveryMode.IMMEDIATE, LocalTime.of(7, 30));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.FIELD, "network", false), null);

        verify(pushDeviceRepository).delete(existingDevice);
        assertThat(response.enabledAlertCategories()).isEmpty();
        assertThat(response.interests()).isEqualTo(new InterestsResponse(List.of(), List.of(), List.of()));
        assertThat(response.quietHours()).isEqualTo(new QuietHoursResponse(true, LocalTime.of(23, 0), LocalTime.of(6, 0), TIME_ZONE));
        assertThat(response.digest()).isEqualTo(new DigestSettingsResponse(AlertDeliveryMode.IMMEDIATE, LocalTime.of(7, 30)));
    }

    @Test
    void keepsDeviceWithEnabledCategoriesWhenLastInterestIsRemoved() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.IOS, EnumSet.of(AlertCategory.KISA_URGENT));
        existingDevice.updateInterests(new AlertInterests(Set.of("fortinet"), Set.of(), Set.of()));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", false), null);

        verify(pushDeviceRepository, never()).delete(any());
        assertThat(response.enabledAlertCategories()).containsExactly(AlertCategory.KISA_URGENT);
        assertThat(response.interests().productCodes()).isEmpty();
    }

    @Test
    void removingForUnknownDeviceReturnsDefaultsWithoutCreating() {
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.empty());

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", false), null);

        verify(pushDeviceRepository, never()).saveAndFlush(any());
        verify(pushDeviceRepository, never()).save(any());
        assertThat(response).isEqualTo(PushDeviceResponse.unregistered(QuietHours.disabledByDefault(),
                DigestSettingsResponse.defaultSettings()));
    }

    @Test
    void removingUnknownCodeKeepsOtherInterests() {
        PushDevice existingDevice = PushDevice.create(PUSH_TOKEN, PushPlatform.ANDROID, EnumSet.noneOf(AlertCategory.class));
        existingDevice.updateInterests(new AlertInterests(Set.of("fortinet"), Set.of(), Set.of()));
        given(pushDeviceRepository.findForUpdateByPushToken(PUSH_TOKEN)).willReturn(Optional.of(existingDevice));

        PushDeviceResponse response = toggleService.toggleInterest(toggle(InterestKind.PRODUCT, "removed-product", false), null);

        assertThat(response.interests().productCodes()).containsExactly("fortinet");
        verify(pushDeviceRepository, never()).delete(any());
    }

    private static InterestToggleRequest toggle(InterestKind kind, String code, boolean isSubscribed) {
        return new InterestToggleRequest(PUSH_TOKEN, PushPlatform.ANDROID, kind, code, isSubscribed);
    }
}
