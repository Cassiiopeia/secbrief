package kr.suhsaechan.secbrief.application.admin.classification;

/**
 * 후보 승인 입력: 새 항목 code·이름·짧은 이름, 주제면 AI 설명, 제품이면 기술 분야·인기 묶음 (없으면 null)
 */
public record CatalogProposalApproval(String code, String name, String shortName, String aiDescription,
                                      String fieldCode, String groupCode) {
}
