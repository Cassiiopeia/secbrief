package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.member.constant.NoticeTargetPlatform;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 앱 실행 시 모달 후보: 플랫폼 > 받을 대상(ALL + 그 플랫폼) > 켜짐·기간 안 > 우선순위 순 최대 5건
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeModalQueryService {

    // 후보 최대 수 (앱이 보지 않기 한 공지를 건너뛰고 다음 것을 고를 여유)
    static final int MAXIMUM_CANDIDATE_COUNT = 5;

    private final NoticeDisplayRepository noticeDisplayRepository;
    private final NotificationRepository notificationRepository;
    private final Clock clock;

    /**
     * requestedPlatform: IOS·ANDROID (대소문자 무시), 그 밖·없음은 전체 대상 공지만
     */
    public NoticeModalListResponse findModalNotices(String requestedPlatform) {
        List<NoticeTargetPlatform> receivableTargets = NoticeTargetPlatform.toReceivableTargets(requestedPlatform);
        List<NoticeDisplay> candidates = noticeDisplayRepository.findModalCandidates(clock.instant(), receivableTargets,
                Limit.of(MAXIMUM_CANDIDATE_COUNT));
        Map<Long, Notification> noticeById = notificationRepository.findAllById(
                        candidates.stream().map(NoticeDisplay::getNotificationId).toList())
                .stream().collect(Collectors.toMap(Notification::getId, Function.identity()));
        return new NoticeModalListResponse(candidates.stream()
                .map(candidate -> toModalResponse(candidate, noticeById.get(candidate.getNotificationId())))
                .filter(Objects::nonNull)
                .toList());
    }

    private static NoticeModalResponse toModalResponse(NoticeDisplay noticeDisplay, Notification notice) {
        if (notice == null) {
            return null;
        }
        return new NoticeModalResponse(notice.getId(), noticeDisplay.getContentVersion(), notice.getTitle(),
                notice.getBody(), NoticeImageResponse.from(noticeDisplay),
                NoticeCallToActionResponse.from(NoticeCallToAction.fromStored(noticeDisplay.getCtaLabel(),
                        noticeDisplay.getCtaAppRoute(), notice.getLinkUrl())),
                noticeDisplay.getDisplayEndsAt());
    }
}
