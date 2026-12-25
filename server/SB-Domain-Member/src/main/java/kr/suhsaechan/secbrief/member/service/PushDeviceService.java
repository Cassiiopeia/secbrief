package kr.suhsaechan.secbrief.member.service;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.common.crypto.RandomSecret;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.account.Account;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
import kr.suhsaechan.secbrief.member.account.AccountFollowedArticleRepository;
import kr.suhsaechan.secbrief.member.account.AccountRepository;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;
import kr.suhsaechan.secbrief.member.dto.DigestSettingsResponse;
import kr.suhsaechan.secbrief.member.dto.InterestsResponse;
import kr.suhsaechan.secbrief.member.dto.PushDeviceResponse;
import kr.suhsaechan.secbrief.member.dto.QuietHoursRequest;
import kr.suhsaechan.secbrief.member.dto.QuietHoursResponse;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.entity.QuietHours;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 알림 기기 관리: 등록·설정 교체(켠 종류, 관심 기술, 받는 방식, 방해 금지 시간)·삭제 (푸시 토큰 기준, 토큰은 로그에 남기지 않음)
 */
@Slf4j
@Service
public class PushDeviceService {

    // 기기가 켜고 끄는 종류 전체 (이전 앱의 기본값)
    private static final Set<AlertCategory> DEVICE_TOGGLE_ALERT_CATEGORIES = Arrays.stream(AlertCategory.values())
            .filter(AlertCategory::isDeviceToggle)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(AlertCategory.class)));

    private final PushDeviceRepository pushDeviceRepository;
    private final AccountRepository accountRepository;
    private final AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    private final AccountFollowedArticleRepository accountFollowedArticleRepository;
    private final TransactionTemplate transactionTemplate;

    public PushDeviceService(PushDeviceRepository pushDeviceRepository, AccountRepository accountRepository,
                             AccountCveSubscriptionRepository accountCveSubscriptionRepository,
                             AccountFollowedArticleRepository accountFollowedArticleRepository,
                             PlatformTransactionManager transactionManager) {
        this.pushDeviceRepository = pushDeviceRepository;
        this.accountRepository = accountRepository;
        this.accountCveSubscriptionRepository = accountCveSubscriptionRepository;
        this.accountFollowedArticleRepository = accountFollowedArticleRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 기기 등록: 방해 금지 시간 검증 > 켠 종류·관심 기술·논문 묶음·계정 구독이 모두 없으면 삭제, 있으면 저장 또는 설정 교체
     * 같은 토큰이 동시에 들어오면 유일 제약 위반 > 한 번 다시 (두 번째는 기존 행을 고침)
     */
    public PushDeviceResponse register(PushDeviceRegisterRequest request) {
        return register(request, null);
    }

    /**
     * 기기 등록 + 로그인한 기기면 계정 연결 (#127, signedInAccountId 없으면 연결 그대로)
     * 계정이 연결된 기기는 요청의 관심 기술·받는 방식을 무시하고 계정 값을 돌려줌 (판정도 계정 값)
     * 다른 계정에 연결된 기기를 로그인 상태로 등록하면 PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT (409)
     * 계정에 연결된 기기를 로그인 토큰 없이 등록하면 아무것도 바꾸지 않음 (읽기 전용 응답)
     */
    public PushDeviceResponse register(PushDeviceRegisterRequest request, Long signedInAccountId) {
        Optional<QuietHours> requestedQuietHours = Optional.ofNullable(request.quietHours())
                .map(PushDeviceService::toQuietHours);
        try {
            return transactionTemplate.execute(status -> saveOrDelete(request, requestedQuietHours, signedInAccountId));
        } catch (DataIntegrityViolationException exception) {
            return transactionTemplate.execute(status -> saveOrDelete(request, requestedQuietHours, signedInAccountId));
        }
    }

    /**
     * 방해 금지 시간 요청 > 값 (모르는 시간대 INVALID_TIME_ZONE, 켰는데 시작 == 끝 QUIET_HOURS_SAME_TIME)
     * 꺼져 있으면 시작 == 끝도 받음 (보류에 쓰지 않음)
     */
    public static QuietHours toQuietHours(QuietHoursRequest request) {
        try {
            ZoneId.of(request.timeZone());
        } catch (DateTimeException exception) {
            throw new CustomException(ErrorCode.INVALID_TIME_ZONE);
        }
        if (request.isEnabled() && request.startTime().equals(request.endTime())) {
            throw new CustomException(ErrorCode.QUIET_HOURS_SAME_TIME);
        }
        return new QuietHours(request.isEnabled(), request.startTime(), request.endTime(), request.timeZone());
    }

    /**
     * 무효 토큰 기기 삭제 (푸시 제공자가 더는 받지 않는다고 알려 준 토큰)
     */
    public int deleteByPushTokens(Collection<String> pushTokens) {
        if (pushTokens.isEmpty()) {
            return 0;
        }
        return transactionTemplate.execute(status -> {
            List<PushDevice> pushDevices = pushDeviceRepository.findAllByPushTokenIn(pushTokens);
            pushDeviceRepository.deleteAll(pushDevices);
            return pushDevices.size();
        });
    }

    /**
     * 이전 앱(0.10 미만, 관심 기술 값 없음)이 기기가 켜고 끄는 세 종류를 모두 보낸 요청인지
     * 새 앱(관심 기술 값 있음)은 세 종류를 모두 골라도 그대로 저장
     */
    static boolean isOldAppDefaultCategoryRequest(PushDeviceRegisterRequest request, Set<AlertCategory> enabledAlertCategories) {
        return request.interests() == null && enabledAlertCategories.containsAll(DEVICE_TOGGLE_ALERT_CATEGORIES);
    }

    // requestedQuietHours 가 비면(이전 앱) 저장된 방해 금지 시간 유지
    // 선택 값이 비면(이전 앱) 저장값 유지, INTEREST 는 켜고 끄는 종류가 아니라 버림, 이전 앱의 세 종류 전부는 그 밖의 고위험만 끔
    private PushDeviceResponse saveOrDelete(PushDeviceRegisterRequest request, Optional<QuietHours> requestedQuietHours,
                                            Long signedInAccountId) {
        Set<AlertCategory> enabledAlertCategories = EnumSet.noneOf(AlertCategory.class);
        request.enabledAlertCategories().stream().filter(AlertCategory::isDeviceToggle).forEach(enabledAlertCategories::add);
        if (isOldAppDefaultCategoryRequest(request, enabledAlertCategories)) {
            // 이전 앱은 켤 때마다 이전 기본값(세 종류 전부)을 다시 보냄 > 그 밖의 고위험만 끔 (V0.9.1 과 같은 규칙, #124)
            enabledAlertCategories.remove(AlertCategory.CRITICAL_CVE);
        }
        Optional<PushDevice> existingDevice = pushDeviceRepository.findForUpdateByPushToken(request.pushToken());
        // 연결 기기 + 로그인 토큰 없음: 읽기만
        if (existingDevice.filter(device -> device.isReadOnlyFor(signedInAccountId)).isPresent()) {
            return toReadOnlyResponse(existingDevice.get());
        }
        // 로그인한 요청이 다른 계정에 연결된 기기를 가져가지 못하게 (계정 전환은 연결 해제 뒤 등록)
        if (existingDevice.filter(device -> device.isLinkedToOtherThan(signedInAccountId)).isPresent()) {
            throw new CustomException(ErrorCode.PUSH_DEVICE_LINKED_TO_OTHER_ACCOUNT);
        }
        Long linkedAccountId = signedInAccountId != null
                ? signedInAccountId
                : existingDevice.map(PushDevice::getAccountId).orElse(null);
        Optional<Account> linkedAccount = linkedAccountId == null ? Optional.empty() : accountRepository.findById(linkedAccountId);
        AlertInterests alertInterests;
        if (linkedAccount.isPresent()) {
            alertInterests = linkedAccount.get().getAlertInterests();
        } else if (request.interests() != null) {
            alertInterests = request.interests().toAlertInterests();
        } else {
            alertInterests = existingDevice.map(PushDevice::getAlertInterests).orElse(AlertInterests.none());
        }

        // 논문 묶음을 켠 기기는 남김 (#193: 알림 설정 화면이 논문 구독을 모름)
        boolean hasPaperDigest = existingDevice.map(pushDevice -> pushDevice.getPaperDigestSettings().isEnabled()).orElse(false);
        // 계정 구독(CVE 변경, 따라간 사안)은 계정의 연결 기기로 보내므로 행을 남김 (#426)
        if (enabledAlertCategories.isEmpty() && alertInterests.isEmpty() && !hasPaperDigest
                && !linkedAccount.map(this::hasAccountSubscription).orElse(false)) {
            // 기기 행은 지워도 방해 금지 시간·받는 방식은 돌려줌: 요청 값 > 지운 행의 값 > 기본값 (앱이 사용자 설정을 기본값으로 덮지 않게, #119)
            // 관심 기술은 비어 있어야 지우므로 늘 없음
            QuietHours keptQuietHours = requestedQuietHours
                    .or(() -> existingDevice.map(PushDevice::getQuietHours))
                    .orElseGet(QuietHours::disabledByDefault);
            DigestSettingsResponse keptDigest = linkedAccount.map(PushDeviceService::toDigestResponse)
                    .or(() -> Optional.ofNullable(request.digest()).map(DigestSettingsResponse::from))
                    .or(() -> existingDevice.map(DigestSettingsResponse::from))
                    .orElseGet(DigestSettingsResponse::defaultSettings);
            existingDevice.ifPresent(pushDeviceRepository::delete);
            log.info("[push device] unregistered : platform={}", request.platform());
            return PushDeviceResponse.unregistered(keptQuietHours, keptDigest);
        }
        PushDevice pushDevice = existingDevice.orElseGet(
                () -> PushDevice.create(request.pushToken(), request.platform(), enabledAlertCategories));
        pushDevice.updateAlertSettings(request.platform(), enabledAlertCategories);
        requestedQuietHours.ifPresent(pushDevice::updateQuietHours);
        String issuedUnlinkKey = null;
        if (linkedAccount.isPresent()) {
            // 계정 값은 계정에만 둠 (기기 행 관심 기술·받는 방식은 로그아웃 때 계정 값으로 채움)
            pushDevice.linkAccount(linkedAccount.get().getId());
            // 로그인 상태의 등록에만 해제 키 새로 발급
            if (signedInAccountId != null) {
                issuedUnlinkKey = RandomSecret.generate();
                pushDevice.replaceUnlinkKeyHash(RandomSecret.toSha256Hex(issuedUnlinkKey));
            }
        } else {
            pushDevice.updateInterests(alertInterests);
            if (request.digest() != null) {
                pushDevice.updateDigestSettings(request.digest().deliveryMode(), request.digest().digestTime());
            }
        }
        if (existingDevice.isEmpty()) {
            // 유일 제약 위반을 이 트랜잭션 안에서 드러내려고 바로 반영
            pushDeviceRepository.saveAndFlush(pushDevice);
        }
        DigestSettingsResponse savedDigest = linkedAccount.map(PushDeviceService::toDigestResponse)
                .orElseGet(() -> DigestSettingsResponse.from(pushDevice));
        log.info("[push device] registered : platform={}, categories={}, interests={}, deliveryMode={}, quietHours={}, isAccountLinked={}",
                request.platform(), enabledAlertCategories, alertInterests.size(), savedDigest.deliveryMode(),
                pushDevice.getQuietHours().isEnabled(), linkedAccount.isPresent());
        return new PushDeviceResponse(List.copyOf(enabledAlertCategories),
                QuietHoursResponse.from(pushDevice.getQuietHours()), InterestsResponse.from(alertInterests), savedDigest,
                issuedUnlinkKey);
    }

    private boolean hasAccountSubscription(Account account) {
        return accountCveSubscriptionRepository.countByAccountId(account.getId()) > 0
                || accountFollowedArticleRepository.countByAccountId(account.getId()) > 0;
    }

    static PushDeviceResponse toReadOnlyResponse(PushDevice pushDevice) {
        log.info("[push device] write ignored : linked device without sign in, platform={}", pushDevice.getPlatform());
        return PushDeviceResponse.readOnly(pushDevice.getEnabledAlertCategories().stream().sorted().toList(),
                QuietHoursResponse.from(pushDevice.getQuietHours()));
    }

    private static DigestSettingsResponse toDigestResponse(Account account) {
        return new DigestSettingsResponse(account.getAlertDeliveryMode(), account.getDigestTime());
    }
}
