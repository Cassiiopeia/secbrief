package kr.suhsaechan.secbrief.application.notification.feedback;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleClassificationState;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.notification.AlertInterestLink;
import kr.suhsaechan.secbrief.application.notification.AlertRoutingPolicy;
import kr.suhsaechan.secbrief.application.notification.DigestBroadening;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackResponse.InterestLinkResponse;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackTarget.NotifiedArticle;
import kr.suhsaechan.secbrief.application.review.alert.AlertMismatchReviewKindHandler;
import kr.suhsaechan.secbrief.application.review.alert.AlertMismatchTarget;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import kr.suhsaechan.secbrief.application.notification.AccountAlertSettingsLookup;
import kr.suhsaechan.secbrief.member.account.AccountAlertSettings;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.PushDevice;
import kr.suhsaechan.secbrief.member.repository.PushDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 알림 피드백 (#165): 검증 > 기기 찾기 > 저장(기기·알림 1쌍에 1행) > 이 알림을 보내게 한 관심 기술 > 처음 낸 오탐 신호면 공통 검토 큐 근거
 * 검토 대상 = 관심 기술 1개 <-> 기사 1건 (관심 기술로 보낸 기사만), 근거 = 사유별 횟수 (기기·토큰은 남기지 않음)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationFeedbackService {

    // 검토 근거 키 앞머리: reason:{사유 code}
    private static final String REASON_EVIDENCE_KEY_PREFIX = "reason:";
    // 검토 대상 표기: {관심 기술 이름} ← {기사 제목}
    private static final String DISPLAY_NAME_DELIMITER = " ← ";

    private final NotificationFeedbackRepository notificationFeedbackRepository;
    private final PushDeviceRepository pushDeviceRepository;
    private final DigestBroadening digestBroadening;
    private final ArticleRepository articleRepository;
    private final TagCatalogProvider tagCatalogProvider;
    private final ReviewItemRecorder reviewItemRecorder;
    private final AccountAlertSettingsLookup accountAlertSettingsLookup;
    private final Clock clock;

    public NotificationFeedbackReasonListResponse findReasons() {
        return new NotificationFeedbackReasonListResponse(notificationFeedbackRepository.findEnabledReasons().stream()
                .map(reason -> new NotificationFeedbackReasonListResponse.ReasonResponse(reason.code(), reason.label()))
                .toList());
    }

    /**
     * 피드백 1건: 없는 기록 RESOURCE_NOT_FOUND, 공지 INVALID_REQUEST, 관련 없어요에 고를 수 없는 사유 NOTIFICATION_FEEDBACK_REASON_NOT_FOUND
     */
    @Transactional
    public NotificationFeedbackResponse submit(long exposedNumber, NotificationFeedbackRequest request) {
        NotificationFeedbackTarget target = findFeedbackTarget(exposedNumber);
        long notificationId = target.notificationId();
        NotificationFeedbackReason reason = toValidReason(request);
        String reasonCode = reason == null ? null : reason.code();
        PushDevice pushDevice = request.pushToken() == null ? null
                : pushDeviceRepository.findByPushToken(request.pushToken()).orElse(null);
        Optional<StoredNotificationFeedback> storedFeedback = pushDevice == null ? Optional.empty()
                : notificationFeedbackRepository.findStoredFeedback(notificationId, pushDevice.getId());
        notificationFeedbackRepository.save(notificationId, pushDevice == null ? null : pushDevice.getId(), request.kind(),
                reasonCode, clock.instant());

        // 범위: 고른 기사 (알림에 있으면) 또는 묶인 기사 전체
        List<NotifiedArticle> scopedArticles = toScopedArticles(target, request.articleId());
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        List<LinkedArticle> linkedArticles = pushDevice == null ? List.of()
                : findLinkedArticles(scopedArticles, toEffectiveInterests(pushDevice));
        boolean isNewMismatchSignal = reason != null && reason.isMismatchSignal()
                && storedFeedback.map(stored -> !stored.isMismatchSignal()).orElse(true);
        if (isNewMismatchSignal) {
            linkedArticles.forEach(linkedArticle -> recordMismatchSignal(linkedArticle, reason, catalog));
        }
        log.info("[notification feedback] saved : notificationId={}, kind={}, reason={}, hasDevice={}, links={}, signals={}",
                notificationId, request.kind(), reasonCode, pushDevice != null, linkedArticles.size(),
                isNewMismatchSignal ? linkedArticles.size() : 0);
        return new NotificationFeedbackResponse(request.kind(), reasonCode, toInterestLinkResponses(linkedArticles, catalog),
                toNonInterestCategories(scopedArticles));
    }

    /** 알림 1건을 보내게 한 이 기기의 관심 기술 (#308, 저장 없음): 거부 조건은 피드백과 같음 (없는 기록, 공지) */
    @Transactional(readOnly = true)
    public NotificationInterestLinkListResponse findInterestLinks(long exposedNumber, NotificationInterestLinkRequest request) {
        NotificationFeedbackTarget target = findFeedbackTarget(exposedNumber);
        List<LinkedArticle> linkedArticles = pushDeviceRepository.findByPushToken(request.pushToken())
                .map(pushDevice -> findLinkedArticles(target.notifiedArticles(), toEffectiveInterests(pushDevice)))
                .orElseGet(List::of);
        return new NotificationInterestLinkListResponse(toInterestLinkResponses(linkedArticles, tagCatalogProvider.getCatalog()));
    }

    // 계정이 연결된 기기는 계정 관심 기술 (#127, 알림 판정과 같은 값)
    private AlertInterests toEffectiveInterests(PushDevice pushDevice) {
        AccountAlertSettings accountSettings = accountAlertSettingsLookup.findForDevice(pushDevice);
        return accountSettings == null ? pushDevice.getAlertInterests() : accountSettings.interests();
    }

    // 대상 기록 (공지는 피드백 없음)
    private NotificationFeedbackTarget findFeedbackTarget(long notificationId) {
        NotificationFeedbackTarget target = notificationFeedbackRepository.findTarget(notificationId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        if (target.kind() == NotificationKind.NOTICE) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        return target;
    }

    // 관련 없어요는 켜진 사유 필수, 도움됐어요는 사유를 버림
    private NotificationFeedbackReason toValidReason(NotificationFeedbackRequest request) {
        if (request.kind() == NotificationFeedbackKind.HELPFUL) {
            return null;
        }
        return notificationFeedbackRepository.findEnabledReasons().stream()
                .filter(reason -> reason.code().equals(request.reasonCode()))
                .findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.NOTIFICATION_FEEDBACK_REASON_NOT_FOUND));
    }

    private static List<NotifiedArticle> toScopedArticles(NotificationFeedbackTarget target, Long articleId) {
        List<NotifiedArticle> pickedArticles = articleId == null ? List.of()
                : target.notifiedArticles().stream().filter(article -> article.articleId() == articleId).toList();
        return pickedArticles.isEmpty() ? target.notifiedArticles() : pickedArticles;
    }

    // 관심 기술로 보낸 기사 x 기기 관심 기술 (알림 판정과 같은 규칙)
    private List<LinkedArticle> findLinkedArticles(List<NotifiedArticle> scopedArticles, AlertInterests interests) {
        List<Long> interestArticleIds = scopedArticles.stream()
                .filter(article -> article.alertCategory() == AlertCategory.INTEREST)
                .map(NotifiedArticle::articleId)
                .toList();
        if (interestArticleIds.isEmpty() || interests.isEmpty()) {
            return List.of();
        }
        Map<Long, Article> articleById = articleRepository.findAllById(interestArticleIds).stream()
                .collect(Collectors.toMap(Article::getId, Function.identity()));
        List<LinkedArticle> linkedArticles = new ArrayList<>();
        for (Long articleId : interestArticleIds) {
            Article article = articleById.get(articleId);
            if (article == null) {
                continue;
            }
            ArticleClassificationState classification = article.getClassificationState();
            AlertRoutingPolicy.findMatchedInterests(classification.getProductCode(), classification.getFieldCode(),
                            classification.getEcosystemCode(),
                            classification.isNotable() || digestBroadening.isEnabled(), interests)
                    .forEach(link -> linkedArticles.add(new LinkedArticle(article, link)));
        }
        return linkedArticles;
    }

    // 검토 근거 1건: 대상 = 관심 기술 <-> 기사, 근거 = 사유별 횟수 +1
    private void recordMismatchSignal(LinkedArticle linkedArticle, NotificationFeedbackReason reason, TagCatalog catalog) {
        AlertMismatchTarget mismatchTarget = new AlertMismatchTarget(linkedArticle.link().kind(), linkedArticle.link().code(),
                linkedArticle.article().getId());
        String displayName = toInterestName(linkedArticle.link(), catalog) + DISPLAY_NAME_DELIMITER
                + toArticleTitle(linkedArticle.article());
        reviewItemRecorder.record(new ReviewSignal(AlertMismatchReviewKindHandler.KIND_CODE, mismatchTarget.toTargetKey(),
                displayName, linkedArticle.link().kind().name(),
                ReviewEvidence.ofCount(REASON_EVIDENCE_KEY_PREFIX + reason.code(), reason.label(), 1)));
    }

    // 응답 관심 기술: 같은 연결은 한 번만 (기사 순서)
    private static List<InterestLinkResponse> toInterestLinkResponses(List<LinkedArticle> linkedArticles, TagCatalog catalog) {
        Set<AlertInterestLink> distinctLinks = new LinkedHashSet<>();
        linkedArticles.forEach(linkedArticle -> distinctLinks.add(linkedArticle.link()));
        return distinctLinks.stream()
                // 연결은 기기의 지금 관심 기술에서 찾으므로 모두 받는 중
                .map(link -> new InterestLinkResponse(link.kind(), link.code(), toInterestName(link, catalog), true))
                .toList();
    }

    // 관심 기술 밖 알림 종류 (악용 중·KISA 긴급·그 밖의 고위험, 알린 순서)
    private static List<AlertCategory> toNonInterestCategories(List<NotifiedArticle> scopedArticles) {
        return scopedArticles.stream().map(NotifiedArticle::alertCategory)
                .filter(alertCategory -> alertCategory != AlertCategory.INTEREST)
                .distinct()
                .toList();
    }

    /** 관심 기술 이름: 카탈로그 이름, 없으면 code */
    public static String toInterestName(AlertInterestLink link, TagCatalog catalog) {
        return catalog.find(CatalogTagKind.valueOf(link.kind().name()), link.code())
                .map(CatalogEntry::name)
                .orElse(link.code());
    }

    private static String toArticleTitle(Article article) {
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        return translatedTitle == null || translatedTitle.isBlank() ? article.getTitle() : translatedTitle;
    }

    // 관심 기술로 이어진 기사 1건
    private record LinkedArticle(Article article, AlertInterestLink link) {
    }
}
