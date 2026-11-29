package kr.suhsaechan.secbrief.application.notification.notice;

import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.NoticeModalEvent;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공지 모달 집계 1건 기록: 사건별 횟수 +1 (기기·사용자 식별 없이), 사건 없음은 MISSING_PARAMETER, 없는 공지는 RESOURCE_NOT_FOUND
 */
@Service
@RequiredArgsConstructor
public class NoticeModalEventService {

    private final NoticeDisplayRepository noticeDisplayRepository;

    @Transactional
    public void record(long noticeId, NoticeModalEvent modalEvent) {
        if (modalEvent == null) {
            throw new CustomException(ErrorCode.MISSING_PARAMETER, "modal event missing");
        }
        int updatedCount = switch (modalEvent) {
            case SHOWN -> noticeDisplayRepository.increaseShownCount(noticeId);
            case CLOSED -> noticeDisplayRepository.increaseClosedCount(noticeId);
            case SNOOZED -> noticeDisplayRepository.increaseSnoozedCount(noticeId);
            case CTA_TAPPED -> noticeDisplayRepository.increaseCtaTappedCount(noticeId);
        };
        if (updatedCount == 0) {
            throw new CustomException(ErrorCode.RESOURCE_NOT_FOUND);
        }
    }
}
