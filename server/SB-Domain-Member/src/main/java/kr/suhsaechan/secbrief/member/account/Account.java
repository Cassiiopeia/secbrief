package kr.suhsaechan.secbrief.member.account;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.Set;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 앱 계정 1개 (#127): Firebase uid, 마지막 로그인 공급자, 프로필 사진 주소(#309), 관심 기술, 받는 방식·요약 시각, 가입·마지막 접속 시각
 * 이름·이메일은 두지 않음. 저장·읽음·좋아요는 각자 표 (account_saved_article, account_read_article, article_like)
 */
@Entity
@Table(name = "account")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Firebase 가 만든 임의 id (로그에 남기지 않음)
    @Column(nullable = false, unique = true, length = 128)
    private String firebaseUid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccountProvider provider;

    // 공급자가 준 프로필 사진 주소, 로그인마다 갱신 (없으면 null, 로그에 남기지 않음)
    @Column(length = ProfileImageUrlPolicy.MAXIMUM_LENGTH)
    private String profileImageUrl;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "account_interest", joinColumns = @JoinColumn(name = "account_id"))
    private Set<AccountInterest> interests = new LinkedHashSet<>();

    // 기본값은 PushDevice 와 같음 (아침 요약 08:00)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlertDeliveryMode alertDeliveryMode = AlertDeliveryMode.DIGEST;

    @Column(nullable = false)
    private LocalTime digestTime = PushDevice.DEFAULT_DIGEST_TIME;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // 장기 미사용 삭제 기준 (로그인·상태 조회 때 갱신)
    @Column(nullable = false)
    private Instant lastSeenAt;

    // 삭제 예정 안내를 앱에 보낸 시각 (안내 1번)
    private Instant deletionNoticeShownAt;

    // 기기 값 옮기기 시트에 답했는지 (옮기기·옮기지 않기 모두)
    @Column(nullable = false)
    private boolean isDeviceStateMergeAnswered;

    // 관심 사안 후속 알림 (기본 켬)
    @Column(nullable = false)
    private boolean isFollowedStoryAlertEnabled = true;

    public static Account create(String firebaseUid, AccountProvider provider, Instant now) {
        Account account = new Account();
        account.firebaseUid = firebaseUid;
        account.provider = provider;
        account.createdAt = now;
        account.lastSeenAt = now;
        return account;
    }

    /** 로그인 1번: 마지막 공급자·프로필 사진·접속 시각 (다시 쓰기 시작하면 삭제 안내 기록도 지움) */
    public void markSignedIn(AccountProvider provider, String profileImageUrl, Instant now) {
        this.provider = provider;
        this.profileImageUrl = profileImageUrl;
        markSeen(now);
    }

    public void markSeen(Instant now) {
        this.lastSeenAt = now;
        this.deletionNoticeShownAt = null;
    }

    public void markDeviceStateMergeAnswered() {
        this.isDeviceStateMergeAnswered = true;
    }

    public void updateFollowedStoryAlert(boolean isEnabled) {
        this.isFollowedStoryAlertEnabled = isEnabled;
    }

    public void markDeletionNoticeShown(Instant now) {
        this.deletionNoticeShownAt = now;
    }

    public AlertInterests getAlertInterests() {
        Set<String> productCodes = new LinkedHashSet<>();
        Set<String> fieldCodes = new LinkedHashSet<>();
        Set<String> ecosystemCodes = new LinkedHashSet<>();
        for (AccountInterest interest : interests) {
            switch (interest.getKind()) {
                case PRODUCT -> productCodes.add(interest.getCode());
                case FIELD -> fieldCodes.add(interest.getCode());
                case ECOSYSTEM -> ecosystemCodes.add(interest.getCode());
            }
        }
        return new AlertInterests(productCodes, fieldCodes, ecosystemCodes);
    }

    /** 관심 기술 교체 (주어진 묶음이 곧 새 상태) */
    public void updateInterests(AlertInterests alertInterests) {
        Set<AccountInterest> requestedInterests = new LinkedHashSet<>();
        alertInterests.productCodes().forEach(code -> requestedInterests.add(new AccountInterest(InterestKind.PRODUCT, code)));
        alertInterests.fieldCodes().forEach(code -> requestedInterests.add(new AccountInterest(InterestKind.FIELD, code)));
        alertInterests.ecosystemCodes().forEach(code -> requestedInterests.add(new AccountInterest(InterestKind.ECOSYSTEM, code)));
        this.interests.retainAll(requestedInterests);
        this.interests.addAll(requestedInterests);
    }

    /** 관심 기술 1개 켜고 끄기 (나머지 유지) */
    public void toggleInterest(InterestKind kind, String code, boolean isSubscribed) {
        AccountInterest interest = new AccountInterest(kind, code);
        if (isSubscribed) {
            this.interests.add(interest);
        } else {
            this.interests.remove(interest);
        }
    }

    public void updateDigestSettings(AlertDeliveryMode alertDeliveryMode, LocalTime digestTime) {
        this.alertDeliveryMode = alertDeliveryMode;
        this.digestTime = digestTime;
    }

    /** 알림 판정에 쓰는 계정 값 (관심 기술, 받는 방식, 요약 시각) */
    public AccountAlertSettings toAlertSettings() {
        return new AccountAlertSettings(getAlertInterests(), alertDeliveryMode, digestTime);
    }
}
