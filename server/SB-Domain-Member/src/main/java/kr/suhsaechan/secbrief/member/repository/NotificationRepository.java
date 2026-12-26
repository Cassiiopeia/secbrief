package kr.suhsaechan.secbrief.member.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // 목록 정렬: 고정 먼저 > 최신순 > 번호 (ALERT 는 고정이 없어 최신순)
    String LIST_ORDER = " order by n.isPinned desc, n.createdAt desc, n.id desc";

    // 앱에 보일 공통 기록: 기기 전용 기록 빼기 + 노출 시작 전인 예약 공지 빼기 (공지 표시 설정의 시작 시각, #130)
    String SHARED_VISIBLE_CONDITION = " n.kind = :kind and n.pushDeviceId is null and n.id not in "
            + "(select d.notificationId from NoticeDisplay d where d.displayStartsAt > :now)";

    // 목록 첫 페이지
    @Query("select n from Notification n where" + SHARED_VISIBLE_CONDITION + LIST_ORDER)
    List<Notification> findFirstPage(@Param("kind") NotificationKind kind, @Param("now") Instant now, Limit limit);

    // 목록 다음 페이지: 커서(고정 여부, 만든 시각, 번호) 뒤 (고정 구간이 끝나면 고정 아닌 구간 처음부터)
    @Query("select n from Notification n where" + SHARED_VISIBLE_CONDITION + " and ("
            + "(:isCursorPinned = true and (n.isPinned = false or (n.isPinned = true and "
            + "(n.createdAt < :createdAt or (n.createdAt = :createdAt and n.id < :id)))))"
            + " or (:isCursorPinned = false and n.isPinned = false and "
            + "(n.createdAt < :createdAt or (n.createdAt = :createdAt and n.id < :id))))"
            + LIST_ORDER)
    List<Notification> findPageAfter(@Param("kind") NotificationKind kind, @Param("isCursorPinned") boolean isCursorPinned,
                                     @Param("createdAt") Instant createdAt, @Param("id") long id,
                                     @Param("now") Instant now, Limit limit);

    // 관리자 공지 표: 전체 (고정 먼저 > 최신순)
    List<Notification> findAllByKindOrderByIsPinnedDescCreatedAtDescIdDesc(NotificationKind kind);

    // 관리자 공지 표 노출 상태 조건 (statusName: ALL 전체, NoticeDisplayStatus 이름, 표시 설정 행이 없으면 모달 꺼짐, 시작 전이면 모달과 무관하게 예약)
    String NOTICE_STATUS_CONDITION = " where n.kind = kr.suhsaechan.secbrief.member.constant.NotificationKind.NOTICE and ("
            + ":statusName = 'ALL'"
            + " or (:statusName = 'INBOX_ONLY' and (d.notificationId is null or (d.isModalEnabled = false"
            + " and (d.displayStartsAt is null or d.displayStartsAt <= :now))))"
            + " or (:statusName = 'SCHEDULED' and d.displayStartsAt > :now)"
            + " or (:statusName = 'ENDED' and d.isModalEnabled = true and d.displayEndsAt <= :now"
            + " and (d.displayStartsAt is null or d.displayStartsAt <= :now))"
            + " or (:statusName = 'SHOWING' and d.isModalEnabled = true and (d.displayStartsAt is null or d.displayStartsAt <= :now)"
            + " and (d.displayEndsAt is null or d.displayEndsAt > :now)))";
    String NOTICE_WITH_DISPLAY = " from Notification n left join NoticeDisplay d on d.notificationId = n.id";

    /**
     * 관리자 공지 표 한 쪽: 노출 상태 조건 > 고정 먼저 > 최신순
     */
    @Query(value = "select n" + NOTICE_WITH_DISPLAY + NOTICE_STATUS_CONDITION + LIST_ORDER,
            countQuery = "select count(n)" + NOTICE_WITH_DISPLAY + NOTICE_STATUS_CONDITION)
    Page<Notification> findNoticePage(@Param("statusName") String statusName, @Param("now") Instant now,
                                      Pageable pageable);

    // 관리자 필터 칩 건수
    @Query("select count(n)" + NOTICE_WITH_DISPLAY + NOTICE_STATUS_CONDITION)
    long countNotices(@Param("statusName") String statusName, @Param("now") Instant now);

    // 종류별 가장 최근 공통 기록 (앱 알림 점: 본 번호보다 크면 새 알림, 기기 전용 기록·예약 공지는 뺌)
    @Query("select n from Notification n where" + SHARED_VISIBLE_CONDITION + " order by n.id desc")
    List<Notification> findLatestVisible(@Param("kind") NotificationKind kind, @Param("now") Instant now, Limit limit);

    // 기간 안 공통 기록 (묶인 기사까지, 알림 추정)
    @Query("select distinct n from Notification n left join fetch n.articles "
            + "where n.kind = :kind and n.pushDeviceId is null and n.createdAt >= :start and n.createdAt < :end")
    List<Notification> findSharedCreatedBetween(@Param("kind") NotificationKind kind, @Param("start") Instant start,
                                                @Param("end") Instant end);

    // 알림에 실린 적 있는 글 (#410): [기기 번호(공통 기록은 null), 글 번호]
    @Query("select n.pushDeviceId, a.articleId from Notification n join n.articles a "
            + "where a.articleId in :articleIds and (n.pushDeviceId is null or n.pushDeviceId in :pushDeviceIds)")
    List<Object[]> findSentArticleRows(@Param("articleIds") Collection<Long> articleIds,
                                       @Param("pushDeviceIds") Collection<Long> pushDeviceIds);

    // 기간 안 공통 알림 기록 수 (관심 기술 화면의 "지금은 N번")
    long countByKindAndPushDeviceIdIsNullAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            NotificationKind kind, Instant start, Instant end);

    // 보관 기간 지난 긴급 알림 기록 정리 (묶인 기사·보류 푸시는 DB 가 함께 지움)
    @Modifying
    @Query(nativeQuery = true, value = "delete from notification where kind in ('ALERT', 'DIGEST', 'PAPER_DIGEST', 'FOLLOWED_STORY_UPDATE', 'CVE_CHANGE') and created_at < :createdBefore")
    int deleteAlertsCreatedBefore(@Param("createdBefore") Instant createdBefore);

    // 기록별 받은 기기 수 더하기 (#148, 엔티티에 없는 열이라 한 줄 update)
    @Modifying
    @Query(nativeQuery = true, value = "update notification set target_device_count = target_device_count + :targetCount, "
            + "accepted_device_count = accepted_device_count + :acceptedCount, "
            + "failed_device_count = failed_device_count + :failedCount, "
            + "unregistered_device_count = unregistered_device_count + :unregisteredCount where id = :notificationId")
    int addDeliveryCounts(@Param("notificationId") long notificationId, @Param("targetCount") int targetCount,
                          @Param("acceptedCount") int acceptedCount, @Param("failedCount") int failedCount,
                          @Param("unregisteredCount") int unregisteredCount);
    boolean existsByPublicNumber(long publicNumber);

    Optional<Notification> findByPublicNumber(long publicNumber);

    Optional<Notification> findByIdAndPushDeviceIdIsNull(long id);

    /** 앱이 보낸 번호 > 기록: 공개 번호 범위면 기기 전용, 그 밖은 공통 기록만 */
    default Optional<Notification> findByExposedNumber(long exposedNumber) {
        return exposedNumber >= Notification.MINIMUM_PUBLIC_NUMBER
                ? findByPublicNumber(exposedNumber)
                : findByIdAndPushDeviceIdIsNull(exposedNumber);
    }

    /** 기기 전용 기록 저장 (공개 번호가 겹치면 다시 뽑음) */
    static Notification saveForDevice(NotificationRepository repository, Notification notification) {
        while (repository.existsByPublicNumber(notification.getPublicNumber())) {
            notification.redrawPublicNumber();
        }
        return repository.save(notification);
    }

}
