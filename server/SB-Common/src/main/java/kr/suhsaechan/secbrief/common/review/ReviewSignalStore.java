package kr.suhsaechan.secbrief.common.review;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 근거 기록 SQL (동시 요청 안전한 upsert 3개): 대상 > 근거 > 근거 수, 무시 기한 지난 대상 다시 대기
 */
@Repository
@RequiredArgsConstructor
class ReviewSignalStore {

    // 대상 upsert: 있으면 마지막 본 때만 (상태·표기 그대로)
    private static final String UPSERT_ITEM_SQL = """
            insert into review_item (kind_code, target_key, display_name, origin, status, evidence_count, first_seen_at, last_seen_at)
            values (:kindCode, :targetKey, :displayName, :origin, :pendingStatus, 0, :seenAt, :seenAt)
            on conflict (kind_code, target_key)
            do update set last_seen_at = greatest(review_item.last_seen_at, excluded.last_seen_at)
            returning id
            """;
    // 근거 upsert: 횟수 근거만 더함 (기사 근거는 이미 있으면 그대로 > 0행)
    private static final String UPSERT_EVIDENCE_SQL = """
            insert into review_item_evidence (item_id, evidence_key, article_id, sample_text, hit_count, first_seen_at, last_seen_at)
            values (:itemId, :evidenceKey, :articleId, :sampleText, :hitCount, :seenAt, :seenAt)
            on conflict (item_id, evidence_key)
            do update set hit_count = review_item_evidence.hit_count + excluded.hit_count,
                          last_seen_at = excluded.last_seen_at,
                          sample_text = coalesce(excluded.sample_text, review_item_evidence.sample_text)
             where cast(:isAccumulating as boolean)
            """;
    private static final String ADD_EVIDENCE_COUNT_SQL = """
            update review_item set evidence_count = evidence_count + :hitCount where id = :itemId
            """;
    // 무시 기한이 지난 무시 대상 > 대기 (영구 무시는 그대로)
    private static final String REOPEN_EXPIRED_IGNORE_SQL = """
            update review_item
               set status = :pendingStatus, resolution_action = null, resolved_target = null, resolved_by = null,
                   resolved_at = null, ignored_until = null, updated_at = (now() at time zone 'Asia/Seoul')
             where id = :itemId and status = :ignoredStatus and ignored_until is not null and ignored_until <= :now
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    long upsertItem(ReviewSignal signal, String displayName, Instant seenAt) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("kindCode", signal.kindCode());
        parameters.put("targetKey", signal.targetKey());
        parameters.put("displayName", displayName);
        parameters.put("origin", signal.origin());
        parameters.put("pendingStatus", ReviewItemStatus.PENDING.name());
        parameters.put("seenAt", Timestamp.from(seenAt));
        return namedParameterJdbcTemplate.queryForObject(UPSERT_ITEM_SQL, parameters, Long.class);
    }

    /** 근거 더하기, 반환은 근거 수에 더한 값 (이미 센 기사 근거면 0) */
    int addEvidence(long itemId, ReviewEvidence evidence, String sampleText, Instant seenAt) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("itemId", itemId);
        parameters.put("evidenceKey", evidence.evidenceKey());
        parameters.put("articleId", evidence.articleId());
        parameters.put("sampleText", sampleText);
        parameters.put("hitCount", evidence.hitCount());
        parameters.put("isAccumulating", evidence.isAccumulating());
        parameters.put("seenAt", Timestamp.from(seenAt));
        int changedRowCount = namedParameterJdbcTemplate.update(UPSERT_EVIDENCE_SQL, parameters);
        if (changedRowCount == 0) {
            return 0;
        }
        namedParameterJdbcTemplate.update(ADD_EVIDENCE_COUNT_SQL, Map.of("itemId", itemId, "hitCount", evidence.hitCount()));
        return evidence.hitCount();
    }

    /** 무시 기한 지났으면 다시 대기, 반환은 다시 올렸는지 */
    boolean reopenIfIgnoreExpired(long itemId, Instant now) {
        return namedParameterJdbcTemplate.update(REOPEN_EXPIRED_IGNORE_SQL, Map.of(
                "itemId", itemId,
                "pendingStatus", ReviewItemStatus.PENDING.name(),
                "ignoredStatus", ReviewItemStatus.IGNORED.name(),
                "now", Timestamp.from(now))) > 0;
    }
}
