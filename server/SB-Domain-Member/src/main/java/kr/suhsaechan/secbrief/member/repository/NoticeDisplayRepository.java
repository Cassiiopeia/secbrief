package kr.suhsaechan.secbrief.member.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeDisplayRepository extends JpaRepository<NoticeDisplay, Long> {

    // 관리자 표 한 쪽의 표시 설정 (행이 없는 공지는 빠짐)
    List<NoticeDisplay> findAllByNotificationIdIn(Collection<Long> notificationIds);

    /**
     * 지금 띄울 모달 후보: 켜짐 + 기간 안 [시작, 끝) + 받을 수 있는 대상 > 우선순위 큰 순 > 최신 공지 순
     */
    @Query("select d from NoticeDisplay d join Notification n on n.id = d.notificationId "
            + "where d.isModalEnabled = true and n.kind = kr.suhsaechan.secbrief.member.constant.NotificationKind.NOTICE "
            + "and (d.displayStartsAt is null or d.displayStartsAt <= :now) "
            + "and (d.displayEndsAt is null or d.displayEndsAt > :now) "
            + "and d.targetPlatform in :targetPlatforms "
            + "order by d.priority desc, n.createdAt desc, n.id desc")
    List<NoticeDisplay> findModalCandidates(@Param("now") Instant now,
                                            @Param("targetPlatforms") Collection<NoticeTargetPlatform> targetPlatforms,
                                            Limit limit);

    // 모달 집계 +1 (사건마다 1개, 바뀐 행 수: 없는 공지면 0)
    @Modifying
    @Query("update NoticeDisplay d set d.modalShownCount = d.modalShownCount + 1 where d.notificationId = :notificationId")
    int increaseShownCount(@Param("notificationId") long notificationId);

    @Modifying
    @Query("update NoticeDisplay d set d.modalClosedCount = d.modalClosedCount + 1 where d.notificationId = :notificationId")
    int increaseClosedCount(@Param("notificationId") long notificationId);

    @Modifying
    @Query("update NoticeDisplay d set d.modalSnoozedCount = d.modalSnoozedCount + 1 where d.notificationId = :notificationId")
    int increaseSnoozedCount(@Param("notificationId") long notificationId);

    @Modifying
    @Query("update NoticeDisplay d set d.modalCtaTappedCount = d.modalCtaTappedCount + 1 where d.notificationId = :notificationId")
    int increaseCtaTappedCount(@Param("notificationId") long notificationId);
}
