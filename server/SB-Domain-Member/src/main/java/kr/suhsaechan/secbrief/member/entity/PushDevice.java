package kr.suhsaechan.secbrief.member.entity;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.AlertDeliveryMode;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 알림을 켠 기기 1대: 푸시 토큰, 플랫폼, 켠 알림 종류, 관심 기술, 받는 방식(바로·아침 요약), 방해 금지 시간, 논문 묶음(#193)
 * 회원이 없어 푸시 토큰이 기기 식별값 (켠 종류·관심 기술·논문 묶음이 모두 없으면 행을 지움)
 */
@Entity
@Table(name = "push_device")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PushDevice extends BaseEntity {

    public static final LocalTime DEFAULT_DIGEST_TIME = LocalTime.of(8, 0);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Expo 푸시 토큰 (로그에 남기지 않음)
    @Column(nullable = false, unique = true, length = 255)
    private String pushToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PushPlatform platform;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "push_device_alert_category", joinColumns = @JoinColumn(name = "push_device_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "alert_category", nullable = false, length = 32)
    private Set<AlertCategory> enabledAlertCategories = EnumSet.noneOf(AlertCategory.class);

    // 새 기기는 꺼짐 (사용자가 켜야만 보류함)
    @Embedded
    private QuietHours quietHours = QuietHours.disabledByDefault();

    // 관심 기술 (제품·분야·생태계 code)
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "push_device_interest", joinColumns = @JoinColumn(name = "push_device_id"))
    private Set<PushDeviceInterest> interests = new LinkedHashSet<>();

    // 긴급이 아닌 관심 소식 받는 방식 (기본 아침 요약)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlertDeliveryMode alertDeliveryMode = AlertDeliveryMode.DIGEST;

    // 아침 요약 시각 (기기 시간대, 기본 08:00)
    @Column(nullable = false)
    private LocalTime digestTime = DEFAULT_DIGEST_TIME;

    // 마지막 아침 요약을 보낸 기기 날짜 (하루 1번)
    private LocalDate lastDigestDate;

    // 계정 정리 예정 푸시를 보낸 시각 (#299): 계정 마지막 접속보다 이르면 다시 대상
    private Instant accountDeletionPushedAt;

    // 논문 묶음 알림 (#193, 기본 꺼짐)
    @Embedded
    private PaperDigestSettings paperDigestSettings = PaperDigestSettings.disabledByDefault();

    // 논문 묶음 구독 분야 (paper_topic.code, 비어 있으면 모든 분야)
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "push_device_paper_topic", joinColumns = @JoinColumn(name = "push_device_id"))
    @Column(name = "topic_code", nullable = false, length = 32)
    private Set<String> paperTopicCodes = new LinkedHashSet<>();

    // 로그인한 기기의 계정 번호 (#127, 없으면 null): 연결되면 관심 기술·받는 방식은 계정 값을 읽음
    private Long accountId;

    // 연결 해제 키 SHA-256 (앱은 원문을 보안 저장소에 보관, 연결이 없으면 null)
    @Column(length = 64)
    private String unlinkKeyHash;

    public static PushDevice create(String pushToken, PushPlatform platform, Set<AlertCategory> enabledAlertCategories) {
        PushDevice pushDevice = new PushDevice();
        pushDevice.pushToken = pushToken;
        pushDevice.updateAlertSettings(platform, enabledAlertCategories);
        return pushDevice;
    }

    /**
     * 알림 설정 교체: 플랫폼 + 켠 종류 전체 (요청이 준 목록이 곧 새 상태)
     */
    public void updateAlertSettings(PushPlatform platform, Set<AlertCategory> enabledAlertCategories) {
        this.platform = platform;
        this.enabledAlertCategories.retainAll(enabledAlertCategories);
        this.enabledAlertCategories.addAll(enabledAlertCategories);
    }

    public void updateQuietHours(QuietHours quietHours) {
        this.quietHours = quietHours;
    }

    /** 관심 기술 교체 (요청이 준 묶음이 곧 새 상태) */
    public void updateInterests(AlertInterests alertInterests) {
        Set<PushDeviceInterest> requestedInterests = alertInterests.toPushDeviceInterests();
        this.interests.retainAll(requestedInterests);
        this.interests.addAll(requestedInterests);
    }

    public AlertInterests getAlertInterests() {
        return AlertInterests.from(interests);
    }

    public void updateDigestSettings(AlertDeliveryMode alertDeliveryMode, LocalTime digestTime) {
        this.alertDeliveryMode = alertDeliveryMode;
        this.digestTime = digestTime;
    }

    /**
     * 아침 요약을 보낼 때인지: 기기 시각이 요약 시각 이후 + 오늘 아직 안 보냄 + 방해 금지 시간 아님
     */
    public boolean isDigestDueAt(Instant now) {
        return isDigestDueAt(now, digestTime);
    }

    /**
     * 아침 요약을 보낼 때인지 (요약 시각을 따로 줌: 계정이 연결된 기기는 계정의 요약 시각, #127)
     */
    public boolean isDigestDueAt(Instant now, LocalTime effectiveDigestTime) {
        ZonedDateTime deviceNow = now.atZone(ZoneId.of(quietHours.getTimeZone()));
        return !deviceNow.toLocalTime().isBefore(effectiveDigestTime)
                && !deviceNow.toLocalDate().equals(lastDigestDate)
                && !quietHours.isActiveAt(now);
    }

    /** 아침 요약 보냄 표시 (기기 날짜) */
    public void markDigestSent(Instant now) {
        this.lastDigestDate = now.atZone(ZoneId.of(quietHours.getTimeZone())).toLocalDate();
    }

    /** 받을 알림이 하나도 없는지 (켠 종류·관심 기술·논문 묶음 모두 없음: 행을 지움) */
    public boolean hasNoAlertSubscription() {
        return enabledAlertCategories.isEmpty() && interests.isEmpty() && !paperDigestSettings.isEnabled();
    }

    /** 논문 묶음 설정 교체 (#193): 주기·요일·시각 + 구독 분야 전체 (요청이 준 묶음이 곧 새 상태) */
    public void updatePaperDigest(PaperDigestSettings requestedSettings, Set<String> topicCodes) {
        this.paperDigestSettings = paperDigestSettings.withSchedule(requestedSettings.getCadence(),
                requestedSettings.getDayOfWeek(), requestedSettings.getDeliveryTime());
        this.paperTopicCodes.retainAll(topicCodes);
        this.paperTopicCodes.addAll(topicCodes);
    }

    /** 논문 묶음을 보낼 때인지: 주기 판정 + 방해 금지 시간 아님 */
    public boolean isPaperDigestDueAt(Instant now) {
        return paperDigestSettings.isDueAt(now, ZoneId.of(quietHours.getTimeZone())) && !quietHours.isActiveAt(now);
    }

    /** 논문 묶음 보냄 표시 (기기 날짜 기준 이번 주) */
    public void markPaperDigestSent(Instant now) {
        paperDigestSettings.markSent(now, ZoneId.of(quietHours.getTimeZone()));
    }

    /** 플랫폼만 교체 (켠 종류·관심 기술은 그대로, #128) */
    public void updatePlatform(PushPlatform platform) {
        this.platform = platform;
    }

    /** 관심 기술 1개 추가 (이미 있으면 그대로, 나머지 관심 기술 유지, #128) */
    public void addInterest(PushDeviceInterest interest) {
        this.interests.add(interest);
    }

    /** 관심 기술 1개 빼기 (없으면 그대로, 나머지 관심 기술 유지, #128) */
    public void removeInterest(PushDeviceInterest interest) {
        this.interests.remove(interest);
    }

    /** 로그인으로 연결할 수 있는지: 연결이 없거나 이미 그 계정 */
    public boolean isLinkableTo(long candidateAccountId) {
        return accountId == null || accountId == candidateAccountId;
    }

    /** 이 계정에 연결된 기기인지 */
    public boolean isLinkedTo(long candidateAccountId) {
        return accountId != null && accountId == candidateAccountId;
    }

    /** 로그인 토큰 없는 요청에는 읽기만 되는 기기 (계정에 연결됨: 설정 바꾸기·삭제 금지) */
    public boolean isReadOnlyFor(Long signedInAccountId) {
        return signedInAccountId == null && accountId != null;
    }

    /** 로그인한 계정이 아닌 다른 계정에 연결된 기기인지 (로그인 요청은 409) */
    public boolean isLinkedToOtherThan(Long signedInAccountId) {
        return signedInAccountId != null && !isLinkableTo(signedInAccountId);
    }

    /** 계정 연결 (로그인, #127) */
    public void linkAccount(long accountId) {
        this.accountId = accountId;
    }

    /** 계정 연결 끊기 (로그아웃·계정 삭제·해제 키) */
    public void unlinkAccount() {
        this.accountId = null;
        this.unlinkKeyHash = null;
    }

    /** 계정 값을 기기에 남기고 연결 끊기 (알림이 끊기지 않게) */
    public void unlinkKeeping(AlertInterests accountInterests, AlertDeliveryMode accountDeliveryMode, LocalTime accountDigestTime) {
        updateInterests(accountInterests);
        updateDigestSettings(accountDeliveryMode, accountDigestTime);
        unlinkAccount();
    }

    public void replaceUnlinkKeyHash(String newUnlinkKeyHash) {
        this.unlinkKeyHash = newUnlinkKeyHash;
    }

    public boolean isUnlinkKeyHashMatched(String candidateHash) {
        // 비교 시간이 일치 길이에 따라 달라지지 않게
        return unlinkKeyHash != null && MessageDigest.isEqual(unlinkKeyHash.getBytes(StandardCharsets.US_ASCII),
                candidateHash.getBytes(StandardCharsets.US_ASCII));
    }

    public boolean isLinkedToAccount() {
        return accountId != null;
    }
}
