package kr.suhsaechan.secbrief.advisory.catalog.proposal;

/**
 * 이름 판정 결과: 쓸 code (없으면 null) + 후보로 올릴 이름 (기존 항목으로 갔거나 새 이름이 없으면 null)
 */
public record CatalogNameResolution(String code, String proposalName) {

    public boolean hasProposal() {
        return proposalName != null;
    }
}
