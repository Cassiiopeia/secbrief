package kr.suhsaechan.secbrief.application.admin.interest;

import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;

/**
 * 관심 기술 항목 1개의 구독 기기 수: 종류·종류 이름, 코드, 이름(카탈로그에 없으면 코드), 보이는지, 기기 수
 */
public record AdminInterestSubscriptionRow(CatalogTagKind kind, String kindLabel, String code, String name, boolean isVisible,
                                           long deviceCount) {
}
