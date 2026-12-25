package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.notification.PushContent;
import kr.suhsaechan.secbrief.application.notification.PushDelivery;
import kr.suhsaechan.secbrief.application.notification.PushDeliveryPlan;
import kr.suhsaechan.secbrief.application.notification.PushDeliveryRecorder;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeForm.ValidatedNotice;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import kr.suhsaechan.secbrief.member.constant.NoticeDisplayStatus;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 공지사항: 표 조회(상태 필터·쪽), 올리기(이미지 > DB > 선택 푸시), 고치기(이미지 교체·빼기, 다시 보여 주기), 고정, 지우기
 * 이미지는 DB 보다 먼저 저장 (DB 실패 시 지움), 밀려난 이미지는 커밋 뒤 정리, 고칠 때 푸시는 다시 보내지 않음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminNoticeService {

    // 푸시 본문에 싣는 공지 본문 앞부분 길이
    static final int PUSH_BODY_LENGTH = 120;
    // 관리자 표 한 쪽 행 수
    public static final int PAGE_SIZE = 20;
    // 노출 상태 필터 "전체" 값
    public static final String ALL_STATUS_NAME = "ALL";

    private final NotificationRepository notificationRepository;
    private final NoticeDisplayRepository noticeDisplayRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final PushSender pushSender;
    private final PushDeliveryRecorder pushDeliveryRecorder;
    private final NoticeWriter noticeWriter;
    private final NoticeImageService noticeImageService;
    private final Clock clock;

    /**
     * 표 한 쪽: 상태 필터(모르는 값은 전체) > 공지 쪽 > 표시 설정 붙이기, 필터 칩 건수 (전체 + 상태 4개)
     */
    @Transactional(readOnly = true)
    public AdminNoticeListResult findNotices(String statusName, int pageNumber) {
        Instant now = clock.instant();
        String filterStatusName = toFilterStatusName(statusName);
        Page<Notification> noticePage = notificationRepository.findNoticePage(filterStatusName, now,
                PageRequest.of(Math.max(pageNumber, 0), PAGE_SIZE));
        Map<Long, NoticeDisplay> displayById = noticeDisplayRepository.findAllByNotificationIdIn(
                        noticePage.getContent().stream().map(Notification::getId).toList())
                .stream().collect(Collectors.toMap(NoticeDisplay::getNotificationId, Function.identity()));
        Map<String, Long> countByStatusName = new LinkedHashMap<>();
        countByStatusName.put(ALL_STATUS_NAME, notificationRepository.countNotices(ALL_STATUS_NAME, now));
        for (NoticeDisplayStatus displayStatus : NoticeDisplayStatus.values()) {
            countByStatusName.put(displayStatus.name(), notificationRepository.countNotices(displayStatus.name(), now));
        }
        return new AdminNoticeListResult(noticePage.map(notice ->
                AdminNoticeRow.from(notice, displayById.get(notice.getId()), now)), filterStatusName, countByStatusName);
    }

    @Transactional(readOnly = true)
    public AdminNoticeRow findNotice(long noticeId) {
        Notification notice = noticeWriter.getNotice(noticeId);
        return AdminNoticeRow.from(notice, noticeDisplayRepository.findById(noticeId).orElse(null), clock.instant());
    }

    /**
     * 푸시를 받을 기기 수 (알림을 켠 기기 전체: 종류를 모두 끈 기기는 행이 없음)
     */
    public long countPushRecipients() {
        return pushDeviceRepository.count();
    }

    /**
     * 올리기: 검증(예약 공지 + 푸시 거부) > (선택) 이미지 저장 > DB 저장 (실패하면 이미지 지움) > (선택) 푸시 발송
     */
    public NoticePublishResult publish(NoticeForm form, NoticeImageUpload imageUpload, boolean shouldSendPush) {
        ValidatedNotice validatedNotice = form.toValidated();
        Instant displayStartsAt = validatedNotice.modalSchedule().displayStartsAt();
        // 예약 공지는 시작 전까지 상세가 없음: 푸시를 누르면 찾을 수 없다는 화면이 됨
        if (shouldSendPush && displayStartsAt != null && displayStartsAt.isAfter(clock.instant())) {
            throw new CustomException(ErrorCode.NOTICE_PUSH_SCHEDULED);
        }
        StoredNoticeImage storedImage = storeIfUploaded(imageUpload);
        Notification notice;
        try {
            notice = noticeWriter.create(validatedNotice, storedImage);
        } catch (RuntimeException exception) {
            deleteUnsavedImage(storedImage);
            throw exception;
        }
        if (!shouldSendPush || !pushSender.isAvailable()) {
            return NoticePublishResult.withoutPush(notice.getId());
        }
        return sendNoticePush(notice);
    }

    /**
     * 고치기: 검증 > (선택) 새 이미지 저장 > DB 고치기 (실패하면 새 이미지 지움) > 밀려난 이미지 정리
     */
    public void update(long noticeId, NoticeForm form, NoticeImageUpload imageUpload) {
        ValidatedNotice validatedNotice = form.toValidated();
        StoredNoticeImage newImage = storeIfUploaded(imageUpload);
        try {
            noticeWriter.update(noticeId, validatedNotice, newImage, form.shouldRemoveImage(), form.shouldShowAgain());
        } catch (RuntimeException exception) {
            deleteUnsavedImage(newImage);
            throw exception;
        }
        cleanUpOrphanImagesQuietly();
    }

    public void turnOffModal(long noticeId) {
        noticeWriter.turnOffModal(noticeId);
    }

    public void changePinned(long noticeId, boolean isPinned) {
        noticeWriter.changePinned(noticeId, isPinned);
    }

    /**
     * 지우기: DB 삭제(이미지는 지울 이미지로 기록) > 저장소 정리
     */
    public AdminNoticeRow delete(long noticeId) {
        AdminNoticeRow deletedRow = noticeWriter.delete(noticeId);
        cleanUpOrphanImagesQuietly();
        return deletedRow;
    }

    private StoredNoticeImage storeIfUploaded(NoticeImageUpload imageUpload) {
        return imageUpload == null || imageUpload.isEmpty() ? null : noticeImageService.store(imageUpload);
    }

    private void deleteUnsavedImage(StoredNoticeImage storedImage) {
        if (storedImage != null) {
            noticeImageService.deleteUnsavedImage(storedImage);
        }
    }

    // 정리 실패는 기록이 남아 관리자 화면에서 다시 시도 (공지 변경은 이미 끝남)
    private void cleanUpOrphanImagesQuietly() {
        try {
            noticeImageService.cleanUpOrphanImages();
        } catch (CustomException exception) {
            log.warn("[admin notice] orphan cleanup skipped : code={}", exception.getErrorCode().name());
        }
    }

    // 기기 전체 > 방해 금지 시간 나눔 > 발송 > 티켓·보류·기기 수·발송 시각 기록
    private NoticePublishResult sendNoticePush(Notification notice) {
        Instant now = clock.instant();
        PushContent pushContent = new PushContent(notice.getId(), notice.getId(), NotificationKind.NOTICE, notice.getTitle(),
                toPushBody(notice.getBody()), null, 0);
        PushDeliveryPlan deliveryPlan = PushDeliveryPlan.of(pushDeviceRepository.findAll().stream()
                .map(pushDevice -> new PushDelivery(pushDevice, pushContent)).toList(), now);
        List<PushSendOutcome> outcomes = deliveryPlan.pushMessages().isEmpty()
                ? List.of()
                : pushSender.send(deliveryPlan.pushMessages());
        pushDeliveryRecorder.recordOutcomes(outcomes, deliveryPlan.deviceIdByPushToken(), now);
        pushDeliveryRecorder.holdDeliveries(deliveryPlan.heldDeliveries(), now);
        pushDeliveryRecorder.queueRetries(deliveryPlan, outcomes, now);
        pushDeliveryRecorder.addDeliveryCounts(PushDeliveryRecorder.toPlanTally(deliveryPlan, outcomes));
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        if (acceptedCount > 0) {
            pushDeliveryRecorder.markPushed(List.of(notice.getId()), now);
        }
        int failedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.FAILED);
        log.info("[admin notice] pushed : noticeId={}, accepted={}, held={}, failed={}", notice.getId(), acceptedCount,
                deliveryPlan.heldDeliveries().size(), failedCount);
        return new NoticePublishResult(notice.getId(), acceptedCount, deliveryPlan.heldDeliveries().size(), failedCount);
    }

    // 상태 필터 값: ALL 또는 NoticeDisplayStatus 이름 (그 밖은 ALL)
    static String toFilterStatusName(String statusName) {
        return Arrays.stream(NoticeDisplayStatus.values()).map(Enum::name)
                .filter(name -> name.equals(statusName))
                .findFirst()
                .orElse(ALL_STATUS_NAME);
    }

    // 줄바꿈은 공백으로 (알림 본문은 한 덩어리), 길면 자름
    static String toPushBody(String noticeBody) {
        String flattenedBody = noticeBody.replaceAll("\\s+", " ").strip();
        return flattenedBody.length() <= PUSH_BODY_LENGTH
                ? flattenedBody
                : TextTruncation.truncateKeepingSurrogatePairs(flattenedBody, PUSH_BODY_LENGTH - 1) + "…";
    }
}
