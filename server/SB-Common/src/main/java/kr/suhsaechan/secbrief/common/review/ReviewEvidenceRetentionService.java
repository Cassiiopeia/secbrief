package kr.suhsaechan.secbrief.common.review;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 근거 보관 정리 (보관 기간이 있는 종류만, 종류 데이터 기준): 오래된 근거 삭제 > 근거 수 다시 셈 > 근거가 다 지워진 대기 대상 삭제
 * 처리·무시한 대상은 근거가 없어도 남김 (처리 기록·무시 유지)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewEvidenceRetentionService {

    private static final String DELETE_OLD_EVIDENCE_SQL = """
            delete from review_item_evidence e using review_item i
             where e.item_id = i.id and i.kind_code = :kindCode and e.last_seen_at < :cutoff
            """;
    private static final String RECOUNT_EVIDENCE_SQL = """
            update review_item i
               set evidence_count = coalesce((select sum(e.hit_count) from review_item_evidence e where e.item_id = i.id), 0)
             where i.kind_code = :kindCode
            """;
    private static final String DELETE_EMPTY_PENDING_SQL = """
            delete from review_item i
             where i.kind_code = :kindCode and i.status = 'PENDING'
               and not exists (select 1 from review_item_evidence e where e.item_id = i.id)
            """;

    private final ReviewKindRepository reviewKindRepository;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final Clock clock;

    /** 반환은 지운 근거 수 (모든 종류 합) */
    @Transactional
    public int deleteExpiredEvidence() {
        Instant now = clock.instant();
        int deletedCount = 0;
        for (ReviewKind kind : reviewKindRepository.findAllByOrderByDisplayOrderAscCodeAsc()) {
            if (!kind.hasEvidenceRetention()) {
                continue;
            }
            Map<String, Object> parameters = Map.of("kindCode", kind.getCode(),
                    "cutoff", Timestamp.from(now.minus(Duration.ofDays(kind.getEvidenceRetentionDays()))));
            int kindDeletedCount = namedParameterJdbcTemplate.update(DELETE_OLD_EVIDENCE_SQL, parameters);
            if (kindDeletedCount == 0) {
                continue;
            }
            namedParameterJdbcTemplate.update(RECOUNT_EVIDENCE_SQL, parameters);
            int removedItemCount = namedParameterJdbcTemplate.update(DELETE_EMPTY_PENDING_SQL, parameters);
            log.info("[review queue] evidence expired : kind={}, evidence={}, items={}", kind.getCode(), kindDeletedCount,
                    removedItemCount);
            deletedCount += kindDeletedCount;
        }
        return deletedCount;
    }
}
