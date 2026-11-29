package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.notification.NotificationOpenRecorder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 알림 누름 기록 API (인증 없음, #129): 앱이 푸시 알림을 눌러 열 때 1번 부름 > 204 (없는 번호도 204, 응답으로 기록 여부를 알리지 않음)
 * 관리자 알림 기록 화면의 누름 수에 쓰임, 기기·사용자 식별값은 받지 않음
 */
@RestController
@RequiredArgsConstructor
public class NotificationOpenController {

    private final NotificationOpenRecorder notificationOpenRecorder;

    @PostMapping("/api/v1/notifications/{notificationId:\\d+}/opens")
    public ResponseEntity<Void> recordNotificationOpen(@PathVariable long notificationId) {
        notificationOpenRecorder.recordOpen(notificationId);
        return ResponseEntity.noContent().build();
    }
}
