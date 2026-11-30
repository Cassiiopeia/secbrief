package kr.suhsaechan.secbrief.advisory.paper;

import java.time.Instant;
import java.util.List;

/**
 * 정규화한 논문 1건 (저장 직전 값): 식별자·같은 논문 판정 키·표시 값·초록·초록 보관 여부
 *
 * @param authorNames 표시용 저자 (앞 3명 + "외 N명")
 * @param abstractHash 초록 해시 (초록 없으면 null)
 */
public record PaperDraft(
        String externalId,
        String doi,
        String titleKey,
        String title,
        String authorNames,
        int authorCount,
        String venueName,
        Instant publishedAt,
        boolean isPublishedAtEstimated,
        String landingUrl,
        String contentLicenseUrl,
        String abstractText,
        String abstractHash,
        boolean isAbstractRetained,
        boolean isPreprint,
        List<String> subjectHints
) {

    public boolean hasAbstract() {
        return abstractText != null;
    }
}
