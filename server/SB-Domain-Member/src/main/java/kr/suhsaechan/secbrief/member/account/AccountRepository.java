package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByFirebaseUid(String firebaseUid);

    // 알림 판정: 기기에 연결된 계정들 + 관심 기술 한 번에
    @Query("select distinct a from Account a left join fetch a.interests where a.id in :accountIds")
    List<Account> findAllWithInterestsByIdIn(@Param("accountIds") Collection<Long> accountIds);

    // 장기 미사용 삭제 대상 (마지막 접속이 기준 시각 이전): 행 잠금 (삭제 중 접속 갱신이 끼어들지 않게)
    @Query(value = "select id from account where last_seen_at < :lastSeenBefore order by id limit :maximumCount for update",
            nativeQuery = true)
    List<Long> lockIdsByLastSeenAtBefore(@Param("lastSeenBefore") Instant lastSeenBefore, @Param("maximumCount") int maximumCount);

    // 장기 미사용 일괄 삭제: 삭제 시점에도 기준 시각 이전인 계정만 > 지운 수 (관심 기술·저장·읽음·좋아요 연쇄)
    @Modifying
    @Query("delete from Account a where a.id in :accountIds and a.lastSeenAt < :lastSeenBefore")
    int deleteInactiveByIdIn(@Param("accountIds") Collection<Long> accountIds, @Param("lastSeenBefore") Instant lastSeenBefore);

    // 계정별 상한 검사 직렬화: 트랜잭션이 끝날 때까지 계정 행 잠금 (계정을 참조하는 insert 는 막지 않음)
    @Query(value = "select id from account where id = :accountId for no key update", nativeQuery = true)
    Long lockById(@Param("accountId") long accountId);

    // 트랜잭션이 끝날 때까지 잡는 DB advisory lock > 잡았는지 (다른 서버가 잡고 있으면 false)
    @Query(value = "select pg_try_advisory_xact_lock(:lockKey)", nativeQuery = true)
    boolean tryAcquireTransactionLock(@Param("lockKey") long lockKey);

    long countByLastSeenAtBefore(Instant lastSeenBefore);

    long countByProvider(AccountProvider provider);
}
