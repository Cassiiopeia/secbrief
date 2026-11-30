package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.application.notification.PushContent;
import kr.suhsaechan.secbrief.application.notification.PushDeliveryRecorder;
import kr.suhsaechan.secbrief.application.paper.PaperDigestRecorder.PaperDigestDelivery;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSendStatus;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 논문 묶음 보내기 (#193, 알림 틱마다): 켠 기기 중 보낼 때가 된 기기(받을 요일·시각 지남, 이번 주 아직, 방해 금지 아님)
 * > 지난 7일 요약 끝난 논문에서 구독 분야만 최대 10편 > 기기 전용 PAPER_DIGEST 기록 > 발송 > 기록
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaperDigestService {

    private final PushDeviceRepository pushDeviceRepository;
    private final PaperRepository paperRepository;
    private final PushSender pushSender;
    private final PaperDigestRecorder paperDigestRecorder;
    private final Clock clock;

    /** @return 접수된 기기 수 */
    public int sendDueDigests() {
        if (!pushSender.isAvailable()) {
            return 0;
        }
        Instant now = clock.instant();
        List<PushDevice> dueDevices = pushDeviceRepository.findAllWithPaperDigestEnabled().stream()
                .filter(pushDevice -> pushDevice.isPaperDigestDueAt(now))
                .toList();
        if (dueDevices.isEmpty()) {
            return 0;
        }
        List<Paper> candidates = paperRepository.findSummarizedCollectedSince(
                now.minus(PaperDigestPolicy.CANDIDATE_COLLECTED_WITHIN), Limit.of(PaperDigestPolicy.CANDIDATE_READ_LIMIT));

        // 기기마다 기록 1건 + 메시지 1건 (담을 논문이 없으면 보냄 표시만)
        List<PushMessage> pushMessages = new ArrayList<>();
        Map<String, PaperDigestDelivery> deliveryByPushToken = new HashMap<>();
        List<Long> emptyDeviceIds = new ArrayList<>();
        for (PushDevice pushDevice : dueDevices) {
            List<Paper> papers = PaperDigestPolicy.selectPapers(candidates, pushDevice.getPaperTopicCodes());
            if (papers.isEmpty()) {
                emptyDeviceIds.add(pushDevice.getId());
                continue;
            }
            String title = PaperDigestPolicy.toTitle(papers);
            String body = PaperDigestPolicy.toBody(papers);
            long notificationId = paperDigestRecorder.saveDigestNotification(pushDevice.getId(), title, body,
                    papers.stream().map(Paper::getId).toList(), now);
            pushMessages.add(new PushContent(notificationId, NotificationKind.PAPER_DIGEST, title, body, null, papers.size())
                    .toPushMessage(pushDevice.getPushToken()));
            deliveryByPushToken.put(pushDevice.getPushToken(), new PaperDigestDelivery(pushDevice.getId(), notificationId));
        }
        if (!emptyDeviceIds.isEmpty()) {
            paperDigestRecorder.markSentWithoutPapers(emptyDeviceIds, now);
        }
        if (pushMessages.isEmpty()) {
            return 0;
        }
        List<PushSendOutcome> outcomes = pushSender.send(pushMessages);
        paperDigestRecorder.recordOutcomes(outcomes, deliveryByPushToken, now);
        int acceptedCount = PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.ACCEPTED);
        log.info("[paper digest] sent : devices={}, accepted={}, failed={}, empty={}", pushMessages.size(), acceptedCount,
                PushDeliveryRecorder.countByStatus(outcomes, PushSendStatus.FAILED), emptyDeviceIds.size());
        return acceptedCount;
    }
}
