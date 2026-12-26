package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.HeldPush;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 방해 금지 모음 푸시를 눌렀을 때 열 상세 (#374): 기기 전용 기록은 알림함 목록에 없어 푸시가 번호를 실어야 닿음
 * 기기 전용 기록이 없으면 없음(알림함), 기사 있는 기록이 1건이면 그 기록, 여러 건이면 기사를 모은 기기 전용 기록 1건
 */
@Service
@RequiredArgsConstructor
public class QuietHoursDetailRecorder {

    static final String TITLE = "방해 금지 시간에 도착한 소식";
    private static final String BODY_SEPARATOR = "\n";

    private final NotificationRepository notificationRepository;

    /** 상세로 열 기록: id(지울 때) + 번호(푸시에 실음) + 이번에 만든 것인지 (발송 실패면 지움) */
    public record DetailNotification(long notificationId, long notificationNumber, boolean isCreated) {
    }

    @Transactional
    public Optional<DetailNotification> prepare(long pushDeviceId, List<HeldPush> heldPushes, Instant now) {
        // 이 기기 전용 + 공통 기록만 (보류 순서), 기사 없는 기록(공지)은 뺌
        List<Long> heldNotificationIds = heldPushes.stream().map(HeldPush::getNotificationId).distinct().toList();
        List<Notification> notifications = notificationRepository.findAllById(heldNotificationIds).stream()
                .filter(notification -> notification.getPushDeviceId() == null
                        || Objects.equals(notification.getPushDeviceId(), pushDeviceId))
                .filter(notification -> !notification.getArticles().isEmpty())
                .sorted(Comparator.comparingInt(notification -> heldNotificationIds.indexOf(notification.getId())))
                .toList();
        if (notifications.stream().noneMatch(notification -> notification.getPushDeviceId() != null)) {
            return Optional.empty();
        }
        if (notifications.size() == 1) {
            return Optional.of(new DetailNotification(notifications.get(0).getId(),
                    notifications.get(0).getExposedNumber(), false));
        }
        Map<Long, AlertCategory> categoryByArticleId = new LinkedHashMap<>();
        notifications.forEach(notification -> notification.getArticles().forEach(article ->
                categoryByArticleId.putIfAbsent(article.getArticleId(), article.getAlertCategory())));
        List<NotificationArticle> articles = new ArrayList<>();
        categoryByArticleId.forEach((articleId, alertCategory) ->
                articles.add(new NotificationArticle(articles.size(), articleId, alertCategory)));
        String body = heldPushes.stream().map(HeldPush::getTitle).distinct().collect(Collectors.joining(BODY_SEPARATOR));
        Notification detail = NotificationRepository.saveForDevice(notificationRepository, Notification.createForDevice(
                NotificationKind.ALERT, pushDeviceId, articles.get(0).getAlertCategory(), TITLE, body,
                articles, now));
        return Optional.of(new DetailNotification(detail.getId(), detail.getExposedNumber(), true));
    }

    /** 보내지 못한 기기의 새 기록 지우기 (다음 틱에 다시 만들어 두 건이 되지 않게) */
    @Transactional
    public void discard(List<Long> notificationIds) {
        notificationIds.forEach(notificationRepository::deleteById);
    }
}
