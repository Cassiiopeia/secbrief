package kr.suhsaechan.secbrief.application.notification;

import java.util.stream.Collectors;
import java.util.function.Function;
import kr.suhsaechan.secbrief.member.account.AccountAlertLogRepository;
import kr.suhsaechan.secbrief.member.account.AccountAlertLog;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.account.FollowedStoryAlertCandidate;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관심 사안 후속 알림 기록: 기기 전용 FOLLOWED_STORY_UPDATE 기록 저장, 발송 결과 반영(전부 실패: 기록 취소, 그 밖: 알림 시각 표시)
 */
@Component
@RequiredArgsConstructor
public class FollowedStoryAlertRecorder {

    static final String TITLE = "관심 사안에 새 소식이 있어요";

    private final NotificationRepository notificationRepository;
    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final PushDeliveryRecorder pushDeliveryRecorder;
    private final AccountAlertLogRepository accountAlertLogRepository;

    /** 기록 저장 > 그 기록의 푸시 글: 가장 최근 기사 1건으로 열고, 새 기사가 여럿이면 "외 N건" */
    @Transactional
    public PushContent saveNotification(long pushDeviceId, Article latestArticle, int newArticleCount, Instant createdAt) {
        String body = UrgentAlertPolicy.toDisplayTitle(latestArticle)
                + (newArticleCount > 1 ? " 외 " + (newArticleCount - 1) + "건" : "");
        Notification notification = NotificationRepository.saveForDevice(notificationRepository, Notification.createForDevice(
                NotificationKind.FOLLOWED_STORY_UPDATE, pushDeviceId, AlertCategory.INTEREST, TITLE, body,
                List.of(new NotificationArticle(0, latestArticle.getId(), AlertCategory.INTEREST)), createdAt));
        return new PushContent(notification.getId(), notification.getExposedNumber(), NotificationKind.FOLLOWED_STORY_UPDATE, TITLE, body,
                latestArticle.getId(), newArticleCount);
    }

    /** 푸시한 알림 기록: 발송 결과 반영 > 알림 시각 표시 > 오늘 보낸 것에 더함 */
    @Transactional
    public void record(List<FollowedStoryAlertCandidate> candidates, List<PushDelivery> pushDeliveries,
                       PushDeliveryPlan deliveryPlan, List<PushSendOutcome> outcomes, Instant sentAt) {
        if (!pushDeliveryRecorder.recordAccountDelivery(pushDeliveries, deliveryPlan, outcomes, sentAt)) {
            return;
        }
        candidates.forEach(candidate -> markAlerted(candidate, sentAt));
        // 계정마다 1통 (같은 사안을 여러 번 따라가도 1번만 셈)
        candidates.stream()
                .collect(Collectors.toMap(FollowedStoryAlertCandidate::accountId, Function.identity(), (first, same) -> first))
                .values()
                .forEach(candidate -> accountAlertLogRepository.add(toLog(candidate),
                        AccountAlertDailyQuota.toAlertDate(sentAt), true, sentAt));
    }

    /** 푸시 없이 알림 처리: 알림함 기록만 저장, 상한에 걸린 것은 다음 날 묶음 대상으로 남김 */
    @Transactional
    public void recordWithoutPush(List<FollowedStoryAlertCandidate> candidates, Article latestArticle,
                                  List<Long> pushDeviceIds, boolean isOverflow, Instant now) {
        int newArticleCount = candidates.getFirst().newArticleCount();
        pushDeviceIds.forEach(pushDeviceId -> saveNotification(pushDeviceId, latestArticle, newArticleCount, now));
        candidates.forEach(candidate -> markAlerted(candidate, now));
        if (isOverflow) {
            accountAlertLogRepository.add(toLog(candidates.getFirst()), AccountAlertDailyQuota.toAlertDate(now), false, now);
        }
    }

    /** 사안 키: 사안으로 묶였으면 사안, 아니면 따라간 기사 */
    static String toStoryKey(FollowedStoryAlertCandidate candidate) {
        return candidate.storyId() == null ? "article:" + candidate.followedArticleId() : "story:" + candidate.storyId();
    }

    private static AccountAlertLog toLog(FollowedStoryAlertCandidate candidate) {
        return new AccountAlertLog(candidate.accountId(), NotificationKind.FOLLOWED_STORY_UPDATE.name(),
                toStoryKey(candidate), candidate.latestArticleId(), false);
    }

    private void markAlerted(FollowedStoryAlertCandidate candidate, Instant alertedAt) {
        accountFollowedArticleRepository.markStoryAlerted(candidate.accountId(), candidate.followedArticleId(), alertedAt);
    }
}
