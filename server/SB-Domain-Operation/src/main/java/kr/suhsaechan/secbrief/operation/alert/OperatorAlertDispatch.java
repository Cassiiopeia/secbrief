package kr.suhsaechan.secbrief.operation.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 운영자 알림 보낸 기록 1통 (#167): 묶은 감지 항목 수, 받는 기기 중 성공·실패 수, 시험 알림 여부
 */
@Entity
@Table(name = "operator_alert_dispatch")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OperatorAlertDispatch {

    // operator_alert_dispatch 열 길이 (V0.19.0 과 같은 값)
    public static final int MAXIMUM_TITLE_LENGTH = 100;
    public static final int MAXIMUM_BODY_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant sentAt;

    @Column(nullable = false, length = MAXIMUM_TITLE_LENGTH)
    private String title;

    @Column(nullable = false, length = MAXIMUM_BODY_LENGTH)
    private String body;

    @Column(nullable = false)
    private int alertCount;

    @Column(nullable = false)
    private int successCount;

    @Column(nullable = false)
    private int failureCount;

    @Column(nullable = false)
    private boolean isTest;

    public static OperatorAlertDispatch record(Instant sentAt, String title, String body, int alertCount,
                                               int successCount, int failureCount, boolean isTest) {
        OperatorAlertDispatch dispatch = new OperatorAlertDispatch();
        dispatch.sentAt = sentAt;
        dispatch.title = TextTruncation.truncateKeepingSurrogatePairs(title, MAXIMUM_TITLE_LENGTH);
        dispatch.body = TextTruncation.truncateKeepingSurrogatePairs(body, MAXIMUM_BODY_LENGTH);
        dispatch.alertCount = alertCount;
        dispatch.successCount = successCount;
        dispatch.failureCount = failureCount;
        dispatch.isTest = isTest;
        return dispatch;
    }
}
