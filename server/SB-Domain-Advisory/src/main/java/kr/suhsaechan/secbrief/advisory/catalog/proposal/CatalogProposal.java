package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogNameNormalizer;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 새 분류 후보 1개 (#144): 종류 + 비교 이름(종류 안에서 유일) + 처음 본 표기 + 나온 곳 + 상태 + 결과 code
 * 근거 기사는 catalog_proposal_article (기사 수·예시 제목·처리 때 재분류 대상)
 */
@Entity
@Table(name = "catalog_proposal")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogProposal extends BaseEntity {

    public static final int MAXIMUM_DISPLAY_NAME_LENGTH = 80;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CatalogTagKind kind;

    @Column(nullable = false, length = CatalogNameNormalizer.MAXIMUM_NORMALIZED_LENGTH)
    private String normalizedName;

    @Column(nullable = false, length = MAXIMUM_DISPLAY_NAME_LENGTH)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CatalogProposalSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CatalogProposalStatus status;

    @Column(length = 64)
    private String resolvedCode;

    @Column(nullable = false)
    private Instant firstSeenAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    private Instant resolvedAt;

    /** 새 후보 (대기), 표기는 80자에서 자름 */
    public static CatalogProposal create(CatalogTagKind kind, String displayName, CatalogProposalSource source,
                                         Instant seenAt) {
        CatalogProposal proposal = new CatalogProposal();
        String strippedName = displayName.strip();
        proposal.kind = kind;
        proposal.normalizedName = CatalogNameNormalizer.normalize(strippedName);
        proposal.displayName = strippedName.length() > MAXIMUM_DISPLAY_NAME_LENGTH
                ? strippedName.substring(0, MAXIMUM_DISPLAY_NAME_LENGTH) : strippedName;
        proposal.source = source;
        proposal.status = CatalogProposalStatus.PENDING;
        proposal.firstSeenAt = seenAt;
        proposal.lastSeenAt = seenAt;
        return proposal;
    }

    public void markSeen(Instant seenAt) {
        this.lastSeenAt = seenAt;
    }

    public boolean isPending() {
        return status == CatalogProposalStatus.PENDING;
    }

    /** 새 항목으로 만듦 */
    public void approve(String createdCode, Instant resolvedAt) {
        resolve(CatalogProposalStatus.APPROVED, createdCode, resolvedAt);
    }

    /** 기존 항목 별칭으로 합침 */
    public void merge(String targetCode, Instant resolvedAt) {
        resolve(CatalogProposalStatus.MERGED, targetCode, resolvedAt);
    }

    public void ignore(Instant resolvedAt) {
        resolve(CatalogProposalStatus.IGNORED, null, resolvedAt);
    }

    private void resolve(CatalogProposalStatus resolvedStatus, String code, Instant resolvedAt) {
        this.status = resolvedStatus;
        this.resolvedCode = code;
        this.resolvedAt = resolvedAt;
    }
}
