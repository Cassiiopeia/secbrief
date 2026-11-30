package kr.suhsaechan.secbrief.application.summary.quality;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefQualityReport;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 브리핑 품질 점검 기록 쓰기 (brief_quality_check): 점검 1건 추가, 시점별 오늘 점검 수 (일괄 점검 하루 상한)
 * 관리자 지표 조회는 AdminBriefingQualityQueryRepository
 */
@Repository
@RequiredArgsConstructor
public class BriefQualityCheckRepository {

    private static final String INSERT_SQL = """
            insert into brief_quality_check (article_id, source_code, check_trigger, check_scope, suspicion_count,
                                             suspicion_kinds, review_item_id, checked_at)
            values (:articleId, :sourceCode, :checkTrigger, :checkScope, :suspicionCount, :suspicionKinds, :reviewItemId, :checkedAt)
            """;
    private static final String COUNT_SINCE_SQL = """
            select count(*) from brief_quality_check where check_trigger = :checkTrigger and checked_at >= :since
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public void insert(long articleId, String sourceCode, BriefQualityCheckTrigger trigger, BriefQualityReport report,
                       Long reviewItemId, Instant checkedAt) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("articleId", articleId);
        parameters.put("sourceCode", sourceCode);
        parameters.put("checkTrigger", trigger.name());
        parameters.put("checkScope", report.scope().name());
        parameters.put("suspicionCount", report.suspicions().size());
        parameters.put("suspicionKinds", report.isSuspicious() ? report.toKindCodes() : null);
        parameters.put("reviewItemId", reviewItemId);
        parameters.put("checkedAt", Timestamp.from(checkedAt));
        namedParameterJdbcTemplate.update(INSERT_SQL, parameters);
    }

    public int countSince(BriefQualityCheckTrigger trigger, Instant since) {
        Integer checkCount = namedParameterJdbcTemplate.queryForObject(COUNT_SINCE_SQL,
                Map.of("checkTrigger", trigger.name(), "since", Timestamp.from(since)), Integer.class);
        return checkCount == null ? 0 : checkCount;
    }
}
