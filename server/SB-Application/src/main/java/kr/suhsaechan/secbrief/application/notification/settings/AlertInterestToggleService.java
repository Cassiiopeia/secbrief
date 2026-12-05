package kr.suhsaechan.secbrief.application.notification.settings;

import kr.suhsaechan.secbrief.application.account.SignedInAccountFinder;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.dto.InterestToggleRequest;
import kr.suhsaechan.secbrief.member.service.PushDeviceInterestToggleService;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 관심 기술 1개 켜고 끄기 (#128): 켤 때 카탈로그 확인 > 저장 > 응답 관심 기술을 있는 code 만 (AlertSettingsService 와 같은 거름)
 * 끌 때는 카탈로그에 없는(지운) code 도 받음 (빼기만 함)
 */
@Service
@RequiredArgsConstructor
public class AlertInterestToggleService {

    private final PushDeviceInterestToggleService pushDeviceInterestToggleService;
    private final TagCatalogProvider tagCatalogProvider;
    private final SignedInAccountFinder signedInAccountFinder;

    public PushDeviceResponse toggleInterest(InterestToggleRequest request, SignedInUser signedInUser) {
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        if (Boolean.TRUE.equals(request.isSubscribed()) && !catalog.hasCode(toCatalogTagKind(request.kind()), request.code())) {
            throw new CustomException(ErrorCode.INTEREST_TAG_NOT_FOUND);
        }
        return AlertSettingsService.toKnownInterestsResponse(pushDeviceInterestToggleService.toggleInterest(request,
                signedInAccountFinder.findAccountId(signedInUser)), catalog);
    }

    /** 관심 기술 종류 > 분류 태그 종류 (PRODUCT·FIELD·ECOSYSTEM 이름이 같음) */
    private static CatalogTagKind toCatalogTagKind(InterestKind kind) {
        return switch (kind) {
            case PRODUCT -> CatalogTagKind.PRODUCT;
            case FIELD -> CatalogTagKind.FIELD;
            case ECOSYSTEM -> CatalogTagKind.ECOSYSTEM;
        };
    }
}
