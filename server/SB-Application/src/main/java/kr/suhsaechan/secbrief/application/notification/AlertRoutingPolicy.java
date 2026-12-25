package kr.suhsaechan.secbrief.application.notification;

import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;

/**
 * 기기별 알림 판정 (한 곳): 기사 1건 x 기기 설정 > 바로·아침 요약·안 알림
 * 순서: 악용 중(KEV 켬) > KISA 긴급(켬) > 관심 일치(긴급이면 바로, 아니면 받는 방식) > 그 밖의 고위험(켬) > 안 알림
 * 관심 일치: 제품은 그 제품 소식 전부, 분야·생태계는 그중 주요만. 뉴스는 관심 알림에 넣지 않음 (목록에서 봄)
 * 아침 요약 넓히기 (#410): 위에서 안 알림인 긴급 아닌 분야·생태계 일치 글은 요약 받는 기기의 요약에 (바로 알림은 늘지 않음)
 */
public final class AlertRoutingPolicy {

    private AlertRoutingPolicy() {
    }

    public static AlertRouteDecision route(AlertCandidate candidate, DeviceAlertSettings settings,
                                           boolean isDigestBroadened) {
        AlertCategory urgentCategory = candidate.urgentCategory();
        if (urgentCategory == AlertCategory.KEV && settings.enabledAlertCategories().contains(AlertCategory.KEV)) {
            return AlertRouteDecision.immediate(AlertCategory.KEV);
        }
        if (urgentCategory == AlertCategory.KISA_URGENT
                && settings.enabledAlertCategories().contains(AlertCategory.KISA_URGENT)) {
            return AlertRouteDecision.immediate(AlertCategory.KISA_URGENT);
        }
        if (!candidate.isNews() && isInterestMatched(candidate, settings.interests())) {
            if (candidate.isUrgent() || settings.deliveryMode() == AlertDeliveryMode.IMMEDIATE) {
                return AlertRouteDecision.immediate(AlertCategory.INTEREST);
            }
            return AlertRouteDecision.digest();
        }
        if (urgentCategory == AlertCategory.CRITICAL_CVE
                && settings.enabledAlertCategories().contains(AlertCategory.CRITICAL_CVE)) {
            return AlertRouteDecision.immediate(AlertCategory.CRITICAL_CVE);
        }
        if (isDigestBroadened && !candidate.isNews() && !candidate.isUrgent() && settings.deliveryMode() == AlertDeliveryMode.DIGEST
                && !findMatchedInterests(candidate.productCode(), candidate.fieldCode(), candidate.ecosystemCode(),
                        true, settings.interests()).isEmpty()) {
            return AlertRouteDecision.digest();
        }
        return AlertRouteDecision.NONE;
    }

    /** 관심 일치: 제품 code 일치, 또는 주요이면서 분야·생태계 code 일치 */
    public static boolean isInterestMatched(AlertCandidate candidate, AlertInterests interests) {
        return !findMatchedInterests(candidate.productCode(), candidate.fieldCode(), candidate.ecosystemCode(),
                candidate.isNotable(), interests).isEmpty();
    }

    /**
     * 기사 분류 값 x 기기 관심 기술 > 맞은 관심 기술 (제품 > 분야 > 생태계, 알림 피드백의 "이 관심 기술 때문에 왔어요"와 같은 규칙, #165)
     */
    public static List<AlertInterestLink> findMatchedInterests(String productCode, String fieldCode, String ecosystemCode,
                                                               boolean isNotable, AlertInterests interests) {
        List<AlertInterestLink> matchedInterests = new ArrayList<>();
        if (productCode != null && interests.productCodes().contains(productCode)) {
            matchedInterests.add(new AlertInterestLink(InterestKind.PRODUCT, productCode));
        }
        if (isNotable && fieldCode != null && interests.fieldCodes().contains(fieldCode)) {
            matchedInterests.add(new AlertInterestLink(InterestKind.FIELD, fieldCode));
        }
        if (isNotable && ecosystemCode != null && interests.ecosystemCodes().contains(ecosystemCode)) {
            matchedInterests.add(new AlertInterestLink(InterestKind.ECOSYSTEM, ecosystemCode));
        }
        return List.copyOf(matchedInterests);
    }
}
