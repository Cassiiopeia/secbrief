package kr.suhsaechan.secbrief.application.notification.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.application.account.SignedInAccountFinder;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestToggleRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.dto.QuietHoursResponse;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.service.PushDeviceInterestToggleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 관심 기술 1개 켜고 끄기 (#128): 켤 때만 카탈로그 확인(INTEREST_TAG_NOT_FOUND), 끌 때는 없는 code 도 받음, 응답은 있는 code 만
 */
class AlertInterestToggleServiceTest {

    private static final String PUSH_TOKEN = "ExponentPushToken[interest-toggle]";

    private final PushDeviceInterestToggleService pushDeviceInterestToggleService = mock(PushDeviceInterestToggleService.class);
    private final TagCatalogProvider tagCatalogProvider = mock(TagCatalogProvider.class);
    private final AlertInterestToggleService alertInterestToggleService =
            new AlertInterestToggleService(pushDeviceInterestToggleService, tagCatalogProvider, mock(SignedInAccountFinder.class));

    @BeforeEach
    void setUpCatalog() {
        given(tagCatalogProvider.getCatalog()).willReturn(TagCatalog.of(List.of(
                CatalogEntry.of(CatalogTagKind.PRODUCT, "fortinet", "Fortinet", "Fortinet", null, "network", true, 1, null),
                CatalogEntry.of(CatalogTagKind.FIELD, "network", "네트워크 장비", "네트워크", null, null, false, 1, null))));
    }

    @Test
    void rejectsTurningOnCodeMissingFromCatalog() {
        assertThatThrownBy(() -> alertInterestToggleService.toggleInterest(toggle(InterestKind.PRODUCT, "removed-product", true), null))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INTEREST_TAG_NOT_FOUND));
        verify(pushDeviceInterestToggleService, never()).toggleInterest(any(), any());
    }

    @Test
    void rejectsTurningOnCodeOfAnotherKind() {
        // network 는 FIELD 에만 있음
        assertThatThrownBy(() -> alertInterestToggleService.toggleInterest(toggle(InterestKind.PRODUCT, "network", true), null))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void allowsTurningOffCodeMissingFromCatalog() {
        given(pushDeviceInterestToggleService.toggleInterest(any(), any())).willReturn(
                PushDeviceResponse.unregistered(QuietHours.disabledByDefault(), DigestSettingsResponse.defaultSettings()));

        PushDeviceResponse response = alertInterestToggleService.toggleInterest(toggle(InterestKind.PRODUCT, "removed-product", false), null);

        verify(pushDeviceInterestToggleService).toggleInterest(any(), any());
        assertThat(response.interests().productCodes()).isEmpty();
    }

    @Test
    void returnsOnlyKnownCodesSorted() {
        given(pushDeviceInterestToggleService.toggleInterest(any(), any())).willReturn(new PushDeviceResponse(
                List.of(AlertCategory.KEV), QuietHoursResponse.from(QuietHours.disabledByDefault()),
                new InterestsResponse(List.of("fortinet", "removed-product"), List.of("network"), List.of("gone")),
                DigestSettingsResponse.defaultSettings()));

        PushDeviceResponse response = alertInterestToggleService.toggleInterest(toggle(InterestKind.PRODUCT, "fortinet", true), null);

        assertThat(response.enabledAlertCategories()).containsExactly(AlertCategory.KEV);
        assertThat(response.interests()).isEqualTo(new InterestsResponse(List.of("fortinet"), List.of("network"), List.of()));
    }

    private static InterestToggleRequest toggle(InterestKind kind, String code, boolean isSubscribed) {
        return new InterestToggleRequest(PUSH_TOKEN, PushPlatform.IOS, kind, code, isSubscribed);
    }
}
