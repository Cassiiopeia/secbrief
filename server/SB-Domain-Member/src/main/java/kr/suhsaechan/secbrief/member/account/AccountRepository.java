package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByFirebaseUid(String firebaseUid);

    // 알림 판정: 기기에 연결된 계정들 + 관심 기술 한 번에
    @Query("select distinct a from Account a left join fetch a.interests where a.id in :accountIds")
    List<Account> findAllWithInterestsByIdIn(@Param("accountIds") Collection<Long> accountIds);

    // 장기 미사용 삭제 대상 (마지막 접속이 기준 시각 이전)
    @Query("select a.id from Account a where a.lastSeenAt < :lastSeenBefore order by a.id")
    List<Long> findIdsByLastSeenAtBefore(@Param("lastSeenBefore") Instant lastSeenBefore);

    long countByLastSeenAtBefore(Instant lastSeenBefore);

    long countByProvider(AccountProvider provider);
}
