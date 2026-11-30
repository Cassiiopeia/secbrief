package kr.suhsaechan.secbrief.operation.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 운영자 알림 받는 브라우저 1개 (#167): 등록한 관리자, Web Push 구독(주소·공개키·인증값), 표시 이름, 전달 결과
 * 브라우저 정보 원문·IP 는 저장하지 않음
 */
@Entity
@Table(name = "operator_alert_subscription")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OperatorAlertSubscription extends BaseEntity {

    // operator_alert_subscription 열 길이 (V0.18.0 과 같은 값)
    public static final int MAXIMUM_ENDPOINT_LENGTH = 1000;
    public static final int MAXIMUM_DEVICE_LABEL_LENGTH = 100;
    private static final int MAXIMUM_ADMIN_USERNAME_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = MAXIMUM_ADMIN_USERNAME_LENGTH)
    private String adminUsername;

    @Column(nullable = false, unique = true, length = MAXIMUM_ENDPOINT_LENGTH)
    private String endpoint;

    @Column(name = "p256dh_key", nullable = false, length = 200)
    private String p256dhKey;

    @Column(nullable = false, length = 100)
    private String authSecret;

    @Column(nullable = false, length = MAXIMUM_DEVICE_LABEL_LENGTH)
    private String deviceLabel;

    private Instant lastSuccessAt;

    private Instant lastFailureAt;

    @Column(nullable = false)
    private int failureCount;

    public static OperatorAlertSubscription create(String adminUsername, String endpoint, String p256dhKey,
                                                   String authSecret, String deviceLabel) {
        OperatorAlertSubscription subscription = new OperatorAlertSubscription();
        subscription.endpoint = endpoint;
        subscription.renew(adminUsername, p256dhKey, authSecret, deviceLabel);
        return subscription;
    }

    /** 같은 구독 주소로 다시 등록 (브라우저가 키를 바꿨거나 다른 관리자가 같은 브라우저에서 등록) */
    public void renew(String adminUsername, String p256dhKey, String authSecret, String deviceLabel) {
        this.adminUsername = TextTruncation.truncateKeepingSurrogatePairs(adminUsername, MAXIMUM_ADMIN_USERNAME_LENGTH);
        this.p256dhKey = p256dhKey;
        this.authSecret = authSecret;
        this.deviceLabel = TextTruncation.truncateKeepingSurrogatePairs(deviceLabel, MAXIMUM_DEVICE_LABEL_LENGTH);
        this.failureCount = 0;
    }

    public void recordSuccess(Instant deliveredAt) {
        this.lastSuccessAt = deliveredAt;
        this.failureCount = 0;
    }

    public void recordFailure(Instant failedAt) {
        this.lastFailureAt = failedAt;
        this.failureCount++;
    }
}
