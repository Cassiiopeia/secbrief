package kr.suhsaechan.secbrief.member.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushDeviceRepository extends JpaRepository<PushDevice, Long> {

    Optional<PushDevice> findByPushToken(String pushToken);

    // 설정·계정 연결을 바꾸는 조회: 행 잠금 (해제 <-> 다시 연결이 겹치지 않게)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from PushDevice d where d.pushToken = :pushToken")
    Optional<PushDevice> findForUpdateByPushToken(@Param("pushToken") String pushToken);

    List<PushDevice> findAllByPushTokenIn(Collection<String> pushTokens);

    // 발송 대상 전체: 켠 종류·관심 기술까지 한 번에 (기기마다 따로 조회하지 않게, 둘 중 하나만 있는 기기도)
    @Query("select distinct d from PushDevice d left join fetch d.enabledAlertCategories left join fetch d.interests")
    List<PushDevice> findAllWithAlertSettings();

    // 논문 묶음을 켠 기기 (구독 분야까지 한 번에, #193)
    @Query("select distinct d from PushDevice d left join fetch d.paperTopicCodes "
            + "where d.paperDigestSettings.cadence <> kr.suhsaechan.secbrief.member.constant.PaperDigestCadence.OFF")
    List<PushDevice> findAllWithPaperDigestEnabled();

    // 계정에 연결된 기기 (#127: 로그아웃·삭제 때 연결 끊기, 관리자 상세)
    List<PushDevice> findAllByAccountId(Long accountId);

    // 장기 미사용 일괄 삭제: 계정들의 연결 기기 + 관심 기술 한 번에
    @Query("select distinct d from PushDevice d left join fetch d.interests where d.accountId in :accountIds")
    List<PushDevice> findAllWithInterestsByAccountIdIn(@Param("accountIds") Collection<Long> accountIds);

    long countByAccountId(Long accountId);

    long countByAccountIdIsNotNull();
}
