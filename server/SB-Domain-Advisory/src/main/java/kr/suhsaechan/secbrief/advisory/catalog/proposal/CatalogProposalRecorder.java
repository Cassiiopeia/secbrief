package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import kr.suhsaechan.secbrief.advisory.catalog.CatalogNameNormalizer;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 분류 후보 1건 > 공통 검토 큐 (#168): 종류 CATALOG_{TOPIC|FIELD|PRODUCT}, 대상 키 = 비교 이름, 근거 = 기사
 * 같은 비교 이름은 한 후보에 근거만 더함 (무시한 후보는 다시 올리지 않음: 분류 종류는 무시 기한 없음), 기존 항목과 같은 이름인지는 부르는 쪽이 먼저 확인 (CatalogNameResolver)
 */
@Component
@RequiredArgsConstructor
public class CatalogProposalRecorder {

    // 분류 후보 검토 종류 code 접두사 (review_kind.code = 접두사 + CatalogTagKind 이름)
    public static final String REVIEW_KIND_CODE_PREFIX = "CATALOG_";
    // 비교 이름 최소 길이 (한 글자 이름은 잡음)
    static final int MINIMUM_NORMALIZED_LENGTH = 2;
    // 처음 본 표기 최대 길이 (#144 후보 표기 길이 그대로)
    static final int MAXIMUM_DISPLAY_NAME_LENGTH = 80;

    private final ReviewItemRecorder reviewItemRecorder;

    /** 호출부 트랜잭션 안 (AI 결과 기록·후보 모으기) */
    public void record(CatalogTagKind kind, String displayName, CatalogProposalSource source, long articleId) {
        String normalizedName = CatalogNameNormalizer.normalize(displayName);
        if (normalizedName.length() < MINIMUM_NORMALIZED_LENGTH) {
            return;
        }
        String strippedName = displayName.strip();
        reviewItemRecorder.record(new ReviewSignal(toReviewKindCode(kind), normalizedName,
                strippedName.length() > MAXIMUM_DISPLAY_NAME_LENGTH ? strippedName.substring(0, MAXIMUM_DISPLAY_NAME_LENGTH) : strippedName,
                source.name(), ReviewEvidence.ofArticle(articleId)));
    }

    /** 분류 종류 > 검토 종류 code */
    public static String toReviewKindCode(CatalogTagKind kind) {
        return REVIEW_KIND_CODE_PREFIX + kind.name();
    }
}
