package kr.suhsaechan.secbrief.web.share;

import java.util.Arrays;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 공유 페이지 버튼 2종 (POST /api/v1/share-events?type= 값 = 이름): 앱에서 열기, 스토어 (App Store·Google Play 공통)
 */
@Getter
@RequiredArgsConstructor
public enum ShareLinkClick {
    OPEN_APP(ApiUsageGroup.SHARE_OPEN_APP_CLICK),
    STORE(ApiUsageGroup.SHARE_STORE_CLICK);

    private final ApiUsageGroup usageGroup;

    /**
     * type 값 > 버튼 (모르는 값이면 빈 값)
     */
    public static Optional<ShareLinkClick> fromType(String type) {
        return Arrays.stream(values()).filter(click -> click.name().equals(type)).findFirst();
    }
}
