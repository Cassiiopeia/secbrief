package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Clock;
import java.time.Instant;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeForm.ValidatedNotice;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.NoticeImageOrphanReason;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.NoticeImageOrphan;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NoticeImageOrphanRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공지 DB 쓰기 (트랜잭션 1개씩): 올리기(글 + 표시 설정), 고치기(이미지 교체·빼기 + 다시 보여 주기), 고정, 지우기
 * 밀려난 이미지 키는 같은 트랜잭션에 지울 이미지로 기록 (저장소 삭제는 커밋 뒤 NoticeImageService)
 */
@Component
@RequiredArgsConstructor
@Transactional
public class NoticeWriter {

    private final NotificationRepository notificationRepository;
    private final NoticeDisplayRepository noticeDisplayRepository;
    private final NoticeImageOrphanRepository noticeImageOrphanRepository;
    private final Clock clock;

    /**
     * 올리기: 공지 저장 > 표시 설정 저장 (이미지는 올린 것이 있으면)
     */
    public Notification create(ValidatedNotice notice, StoredNoticeImage storedImage) {
        Notification savedNotice = notificationRepository.save(Notification.createNotice(notice.title(), notice.body(),
                notice.linkUrl(), notice.isPinned(), clock.instant()));
        NoticeDisplay noticeDisplay = NoticeDisplay.defaultsFor(savedNotice.getId());
        applySettings(noticeDisplay, notice);
        if (storedImage != null) {
            noticeDisplay.changeImage(storedImage.objectKey(), storedImage.width(), storedImage.height());
        }
        noticeDisplayRepository.save(noticeDisplay);
        return savedNotice;
    }

    /**
     * 고치기: 글 > 표시 설정 > 이미지(새로 올림 > 교체, 빼기 > 없음, 그 외 유지) > (선택) 내용 판 +1
     * 표시 설정 행이 없는 공지(배포 전환 중 이전 서버가 올림)는 기본값 행을 만들어 고침
     */
    public void update(long noticeId, ValidatedNotice notice, StoredNoticeImage newImage, boolean shouldRemoveImage,
                       boolean shouldShowAgain) {
        Instant now = clock.instant();
        getNotice(noticeId).updateNotice(notice.title(), notice.body(), notice.linkUrl(), notice.isPinned(), now);
        NoticeDisplay noticeDisplay = noticeDisplayRepository.findById(noticeId)
                .orElseGet(() -> NoticeDisplay.defaultsFor(noticeId));
        applySettings(noticeDisplay, notice);
        if (newImage != null) {
            recordOrphanIfPresent(noticeDisplay.getImageObjectKey(), NoticeImageOrphanReason.IMAGE_REPLACED, now);
            noticeDisplay.changeImage(newImage.objectKey(), newImage.width(), newImage.height());
        } else if (shouldRemoveImage && noticeDisplay.hasImage()) {
            recordOrphanIfPresent(noticeDisplay.getImageObjectKey(), NoticeImageOrphanReason.IMAGE_REMOVED, now);
            noticeDisplay.changeImage(null, null, null);
        }
        if (shouldShowAgain) {
            noticeDisplay.increaseContentVersion();
        }
        noticeDisplayRepository.save(noticeDisplay);
    }

    /**
     * 모달 내리기: 모달만 끔 (기간·우선순위·대상은 그대로 두어 다시 켜기 쉽게, 알림함 글은 그대로)
     */
    public void turnOffModal(long noticeId) {
        getNotice(noticeId);
        NoticeDisplay noticeDisplay = noticeDisplayRepository.findById(noticeId)
                .orElseGet(() -> NoticeDisplay.defaultsFor(noticeId));
        noticeDisplay.changeModal(false, noticeDisplay.getDisplayStartsAt(), noticeDisplay.getDisplayEndsAt(),
                noticeDisplay.getPriority(), noticeDisplay.getTargetPlatform());
        noticeDisplayRepository.save(noticeDisplay);
    }

    public void changePinned(long noticeId, boolean isPinned) {
        getNotice(noticeId).changePinned(isPinned, clock.instant());
    }

    /**
     * 지우기: 이미지 키를 지울 이미지로 기록 > 표시 설정 > 공지 (보류 중인 푸시는 DB 가 함께 지움)
     */
    public AdminNoticeRow delete(long noticeId) {
        Instant now = clock.instant();
        Notification notice = getNotice(noticeId);
        NoticeDisplay noticeDisplay = noticeDisplayRepository.findById(noticeId).orElse(null);
        AdminNoticeRow deletedRow = AdminNoticeRow.from(notice, noticeDisplay, now);
        if (noticeDisplay != null) {
            recordOrphanIfPresent(noticeDisplay.getImageObjectKey(), NoticeImageOrphanReason.NOTICE_DELETED, now);
            noticeDisplayRepository.delete(noticeDisplay);
        }
        notificationRepository.delete(notice);
        return deletedRow;
    }

    // 모달 설정·버튼·이미지 설명
    private static void applySettings(NoticeDisplay noticeDisplay, ValidatedNotice notice) {
        NoticeModalSchedule modalSchedule = notice.modalSchedule();
        noticeDisplay.changeModal(modalSchedule.isModalEnabled(), modalSchedule.displayStartsAt(),
                modalSchedule.displayEndsAt(), modalSchedule.priority(), modalSchedule.targetPlatform());
        noticeDisplay.changeCallToAction(notice.callToActionLabel(), notice.appRoute());
        noticeDisplay.changeImageAltText(notice.imageAltText());
    }

    private void recordOrphanIfPresent(String objectKey, NoticeImageOrphanReason reason, Instant now) {
        if (objectKey != null && !noticeImageOrphanRepository.existsByObjectKey(objectKey)) {
            noticeImageOrphanRepository.save(NoticeImageOrphan.of(objectKey, reason, now));
        }
    }

    Notification getNotice(long noticeId) {
        return notificationRepository.findById(noticeId)
                .filter(Notification::isNotice)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
