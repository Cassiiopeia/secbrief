package kr.suhsaechan.secbrief.application.account;

import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsRequest;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.dto.QuietHoursResponse;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 중 관심 기술·받는 방식 바꾸기 (/api/v1/me/**): 계정에만 저장 (연결된 기기 알림 판정이 계정 값을 읽음)
 * 응답 모양은 기기 API 와 같음 (InterestsResponse, 단건 켜고 끄기는 PushDeviceResponse, DigestSettingsResponse)
 */
@Service
@RequiredArgsConstructor
public class AccountAlertSettingsService {

    private final SignedInAccountFinder signedInAccountFinder;
    private final AccountStateReader accountStateReader;
    private final TagCatalogProvider tagCatalogProvider;
    private final PushDeviceRepository pushDeviceRepository;

    /** 관심 기술 교체 (카탈로그에 없는 code 는 빠짐) */
    @Transactional
    public InterestsResponse replaceInterests(SignedInUser signedInUser, InterestsRequest request) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        account.updateInterests(accountStateReader.toKnownInterests(request.toAlertInterests()));
        return InterestsResponse.from(account.getAlertInterests());
    }

    /**
     * 관심 기술 1개 켜고 끄기: 켤 때 카탈로그에 없으면 INTEREST_TAG_NOT_FOUND, 끌 때는 없는 code 도 받음
     * 응답의 알림 종류·방해 금지 시간은 pushToken 기기 값 (내 계정에 연결된 기기만, 아니면 빈 목록·기본값)
     */
    @Transactional
    public PushDeviceResponse toggleInterest(SignedInUser signedInUser, AccountInterestToggleRequest request) {
        boolean isSubscribed = Boolean.TRUE.equals(request.isSubscribed());
        if (isSubscribed && !tagCatalogProvider.getCatalog().hasCode(toCatalogTagKind(request.kind()), request.code())) {
            throw new CustomException(ErrorCode.INTEREST_TAG_NOT_FOUND);
        }
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        account.toggleInterest(request.kind(), request.code(), isSubscribed);
        Optional<PushDevice> pushDevice = request.pushToken() == null ? Optional.empty()
                : pushDeviceRepository.findByPushToken(request.pushToken())
                        .filter(device -> device.isLinkedTo(account.getId()));
        return new PushDeviceResponse(
                pushDevice.map(device -> device.getEnabledAlertCategories().stream().sorted().toList()).orElse(List.of()),
                QuietHoursResponse.from(pushDevice.map(PushDevice::getQuietHours).orElseGet(QuietHours::disabledByDefault)),
                InterestsResponse.from(accountStateReader.toKnownInterests(account.getAlertInterests())),
                new DigestSettingsResponse(account.getAlertDeliveryMode(), account.getDigestTime()));
    }

    @Transactional
    public DigestSettingsResponse updateDigest(SignedInUser signedInUser, DigestSettingsRequest request) {
        Account account = signedInAccountFinder.requireAccount(signedInUser);
        account.updateDigestSettings(request.deliveryMode(), request.digestTime());
        return new DigestSettingsResponse(account.getAlertDeliveryMode(), account.getDigestTime());
    }

    /** 관심 기술 종류 > 분류 태그 종류 (이름이 같음) */
    private static CatalogTagKind toCatalogTagKind(InterestKind kind) {
        return switch (kind) {
            case PRODUCT -> CatalogTagKind.PRODUCT;
            case FIELD -> CatalogTagKind.FIELD;
            case ECOSYSTEM -> CatalogTagKind.ECOSYSTEM;
        };
    }
}
