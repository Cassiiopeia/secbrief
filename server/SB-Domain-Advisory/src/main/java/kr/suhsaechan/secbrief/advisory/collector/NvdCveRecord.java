package kr.suhsaechan.secbrief.advisory.collector;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;

/**
 * NVD CVE 1건의 지금 값 (점수와 무관하게 전부): 수집(9.0 이상만 기사로)과 변경 추적(우리 CVE 대조)이 함께 씀
 * 점수가 없으면 baseScore·cvssVersion·cvssScoreText null, sourceFacts 는 응답 값 그대로(없는 필드는 빠짐)
 */
public record NvdCveRecord(
        String cveId,
        Instant publishedAt,
        // 응답 lastModified (없거나 깨졌으면 null)
        Instant lastModifiedAt,
        // vulnStatus 원문 (Received, Awaiting Analysis, Analyzed, Modified, Deferred, Rejected ...)
        String vulnStatus,
        // 첫 영어 설명 (없으면 빈 문자열)
        String description,
        BigDecimal cvssScore,
        String cvssVersion,
        List<SourceFact> sourceFacts
) {

    // NVD 철회 상태 값
    public static final String REJECTED_STATUS = "Rejected";

    public NvdCveRecord {
        sourceFacts = sourceFacts == null ? List.of() : List.copyOf(sourceFacts);
    }

    /** NVD 가 철회(Rejected)한 기록인지 */
    public boolean isRejected() {
        return REJECTED_STATUS.equalsIgnoreCase(vulnStatus);
    }

    /** 점수가 있는지 */
    public boolean hasCvssScore() {
        return cvssScore != null;
    }
}
