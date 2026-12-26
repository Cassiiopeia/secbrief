package kr.suhsaechan.secbrief.application.notification.inbox;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.constant.ResponseGuideSection;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ResponseGuideItemResponse;
import kr.suhsaechan.secbrief.advisory.dto.ResponseGuideSectionResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperQueryService;
import kr.suhsaechan.secbrief.advisory.paper.dto.PaperSummaryResponse;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.service.ResponseGuideQueryService;
import kr.suhsaechan.secbrief.application.notification.MorningDigestPolicy;
import kr.suhsaechan.secbrief.application.notification.UrgentAlertPolicy;
import kr.suhsaechan.secbrief.application.notification.inbox.NotificationDigestResponse.DigestFieldSectionResponse;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeCallToAction;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeCallToActionResponse;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeImageResponse;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.request.PageSizePolicy;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.constant.NotificationKind;
import kr.suhsaechan.secbrief.member.entity.Notification;
import kr.suhsaechan.secbrief.member.entity.NoticeDisplay;
import kr.suhsaechan.secbrief.member.entity.NotificationArticle;
import kr.suhsaechan.secbrief.member.repository.NoticeDisplayRepository;
import kr.suhsaechan.secbrief.member.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 알림함 조회: 종류별 목록(커서 페이지, 공통 기록만, 예약 공지 뺌), 종류별 최근 번호, 상세(종류별 기사 묶음 + 기사별 대응 안내 요약 + 아침 요약 묶음 + 공지 이미지·버튼)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationQueryService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAXIMUM_PAGE_SIZE = 50;
    // 목록에 싣는 공지 본문 앞부분 길이
    static final int NOTICE_PREVIEW_LENGTH = 120;
    // 대응 안내 요약을 붙이는 기사 수 (기사마다 모아보기 조회 1회, 한 알림에 최대 200건이라 앞쪽만)
    static final int MAXIMUM_GUIDED_ARTICLE_COUNT = 20;

    private final NotificationRepository notificationRepository;
    private final ArticleRepository articleRepository;
    private final ResponseGuideQueryService responseGuideQueryService;
    private final TagCatalogProvider tagCatalogProvider;
    private final NoticeDisplayRepository noticeDisplayRepository;
    private final PaperQueryService paperQueryService;
    private final Clock clock;

    /**
     * 목록 1페이지: 커서 해석 > 한 건 더 조회 > 묶인 기사 조회 > 대표 기사 제목·목록용 요약 붙이기 > 다음 커서
     * pageSize: 없거나 범위 밖이면 기본·상한으로 맞춤
     */
    public NotificationPageResponse findNotifications(NotificationKind kind, String cursor, Integer pageSize) {
        int fetchSize = toPageSize(pageSize);
        List<Notification> notifications = cursor == null || cursor.isBlank()
                ? notificationRepository.findFirstPage(kind, clock.instant(), Limit.of(fetchSize + 1))
                : findPageAfter(kind, NotificationCursor.decode(cursor), fetchSize + 1);

        boolean hasNextPage = notifications.size() > fetchSize;
        List<Notification> pageNotifications = hasNextPage ? notifications.subList(0, fetchSize) : notifications;
        // 목록용 요약(최고 CVSS·악용 중)이 묶인 기사 전체를 봐서 페이지 기사를 한 번에 조회
        Map<Long, Article> articleById = findArticlesById(pageNotifications.stream()
                .flatMap(notification -> notification.getArticles().stream())
                .map(NotificationArticle::getArticleId)
                .distinct()
                .toList());
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        String nextCursor = null;
        if (hasNextPage) {
            Notification lastNotification = pageNotifications.get(pageNotifications.size() - 1);
            nextCursor = NotificationCursor.encode(lastNotification.isPinned(), lastNotification.getCreatedAt(),
                    lastNotification.getId());
        }
        return new NotificationPageResponse(pageNotifications.stream()
                .map(notification -> toSummaryResponse(notification, articleById, catalog))
                .toList(), nextCursor);
    }

    public NotificationLatestResponse findLatestIds() {
        return new NotificationLatestResponse(findLatestId(NotificationKind.ALERT), findLatestId(NotificationKind.NOTICE));
    }

    /**
     * 상세 (공지는 표시 설정의 이미지·버튼 포함): 없거나 보관 기간이 지나 지운 기록, 노출 시작 전인 예약 공지는 RESOURCE_NOT_FOUND
     */
    public NotificationDetailResponse findNotification(long notificationId) {
        Notification notification = notificationRepository.findByExposedNumber(notificationId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        Map<Long, Article> articleById = findArticlesById(
                notification.getArticles().stream().map(NotificationArticle::getArticleId).toList());
        NotificationSummaryResponse summary = toSummaryResponse(notification, articleById, tagCatalogProvider.getCatalog());
        NoticeDisplay noticeDisplay = notification.isNotice()
                ? noticeDisplayRepository.findById(notification.getId()).orElse(null)
                : null;
        // 노출 시작 전인 예약 공지는 없는 것처럼 (알림·링크로 먼저 들어와도 내용이 새지 않게)
        if (noticeDisplay != null && noticeDisplay.isScheduledAt(clock.instant())) {
            throw new CustomException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return new NotificationDetailResponse(summary.id(), summary.kind(), summary.alertCategory(),
                summary.alertCategories(), summary.title(), notification.getBody(), notification.getLinkUrl(),
                summary.leadArticleId(), summary.leadArticleTitle(), summary.articleCount(), summary.isPinned(),
                summary.createdAt(), summary.updatedAt(), summary.pushedAt(),
                toArticleSections(notification.getArticles(), articleById),
                toArticleGuides(notification.getArticles(), articleById),
                notification.getKind() == NotificationKind.DIGEST ? toDigest(notification, articleById) : null,
                summary.highlight(), NoticeImageResponse.from(noticeDisplay), toNoticeCallToAction(notification, noticeDisplay),
                notification.getKind() == NotificationKind.PAPER_DIGEST ? toPaperDigest(notification) : null);
    }

    // 공지 버튼: 표시 설정의 앱 화면·글자 + 링크 (행이 없는 공지는 링크만)
    private static NoticeCallToActionResponse toNoticeCallToAction(Notification notification, NoticeDisplay noticeDisplay) {
        if (!notification.isNotice()) {
            return null;
        }
        return NoticeCallToActionResponse.from(NoticeCallToAction.fromStored(
                noticeDisplay == null ? null : noticeDisplay.getCtaLabel(),
                noticeDisplay == null ? null : noticeDisplay.getCtaAppRoute(), notification.getLinkUrl()));
    }

    // 아침 요약: 남은 기사 (요약 순서) > 꼭 볼 것(주요) + 분야별 묶음
    private NotificationDigestResponse toDigest(Notification notification, Map<Long, Article> articleById) {
        List<Article> articles = notification.getArticles().stream()
                .map(notificationArticle -> articleById.get(notificationArticle.getArticleId()))
                .filter(Objects::nonNull)
                .toList();
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        List<DigestFieldSectionResponse> fieldSections = MorningDigestPolicy.toFieldCountByCode(articles, catalog).keySet()
                .stream()
                .map(fieldCode -> new DigestFieldSectionResponse(fieldCode, articles.stream()
                        .filter(article -> MorningDigestPolicy.toFieldCode(article, catalog).equals(fieldCode))
                        .map(ArticleResponse::from)
                        .toList()))
                .toList();
        return new NotificationDigestResponse(articles.size(),
                articles.stream().filter(article -> article.getClassificationState().isNotable()).map(ArticleResponse::from).toList(), fieldSections);
    }

    // 논문 묶음: 보낸 순서대로 남은 논문 (숨기거나 지운 논문은 뺌)
    private NotificationPaperDigestResponse toPaperDigest(Notification notification) {
        Map<Long, Paper> paperById = paperQueryService.findVisiblePapersById(notification.getPaperIds());
        return new NotificationPaperDigestResponse(notification.getPaperIds().size(), notification.getPaperIds().stream()
                .map(paperById::get)
                .filter(Objects::nonNull)
                .map(PaperSummaryResponse::from)
                .toList());
    }

    private List<Notification> findPageAfter(NotificationKind kind, NotificationCursor cursor, int limit) {
        return notificationRepository.findPageAfter(kind, cursor.isPinned(), cursor.createdAt(), cursor.id(), clock.instant(),
                Limit.of(limit));
    }

    private Long findLatestId(NotificationKind kind) {
        return notificationRepository.findLatestVisible(kind, clock.instant(), Limit.of(1)).stream()
                .findFirst().map(Notification::getId).orElse(null);
    }

    private Map<Long, Article> findArticlesById(Collection<Long> articleIds) {
        return articleIds.isEmpty()
                ? Map.of()
                : articleRepository.findAllById(articleIds).stream()
                        .collect(Collectors.toMap(Article::getId, Function.identity()));
    }

    // 종류 순서대로 묶음 (기사가 하나도 남지 않은 종류는 뺌)
    private static List<NotificationArticleSectionResponse> toArticleSections(List<NotificationArticle> notificationArticles,
                                                                              Map<Long, Article> articleById) {
        List<NotificationArticleSectionResponse> articleSections = new ArrayList<>();
        for (AlertCategory alertCategory : UrgentAlertPolicy.CATEGORY_PRIORITY) {
            List<ArticleResponse> articles = notificationArticles.stream()
                    .filter(notificationArticle -> notificationArticle.getAlertCategory() == alertCategory)
                    .map(notificationArticle -> articleById.get(notificationArticle.getArticleId()))
                    .filter(Objects::nonNull)
                    .map(ArticleResponse::from)
                    .toList();
            if (!articles.isEmpty()) {
                articleSections.add(new NotificationArticleSectionResponse(alertCategory, articles));
            }
        }
        return articleSections;
    }

    // 알림 순서대로 앞 20건: 브리핑 대응 + 구역별 건수 + 첫 공식 대응
    private List<NotificationArticleGuideResponse> toArticleGuides(List<NotificationArticle> notificationArticles,
                                                                  Map<Long, Article> articleById) {
        return notificationArticles.stream()
                .map(notificationArticle -> articleById.get(notificationArticle.getArticleId()))
                .filter(Objects::nonNull)
                .distinct()
                .limit(MAXIMUM_GUIDED_ARTICLE_COUNT)
                .map(this::toArticleGuide)
                .toList();
    }

    private NotificationArticleGuideResponse toArticleGuide(Article article) {
        List<ResponseGuideSectionResponse> sections = responseGuideQueryService.findResponseGuideSections(article);
        ResponseGuideItemResponse leadOfficialItem = sections.stream()
                .filter(section -> section.section() == ResponseGuideSection.OFFICIAL)
                .flatMap(section -> section.items().stream())
                .findFirst()
                .orElse(null);
        List<String> actions = article.getSummaryState().hasBrief()
                ? article.getDisplayBrief().actions()
                : List.of();
        return new NotificationArticleGuideResponse(article.getId(), actions,
                countSection(sections, ResponseGuideSection.OFFICIAL), countSection(sections, ResponseGuideSection.FACT),
                countSection(sections, ResponseGuideSection.NEWS), leadOfficialItem);
    }

    private static int countSection(List<ResponseGuideSectionResponse> sections, ResponseGuideSection section) {
        return sections.stream()
                .filter(sectionResponse -> sectionResponse.section() == section)
                .mapToInt(ResponseGuideSectionResponse::totalCount)
                .sum();
    }

    private static NotificationSummaryResponse toSummaryResponse(Notification notification,
                                                                 Map<Long, Article> articleById, TagCatalog catalog) {
        Long leadArticleId = toLeadArticleId(notification);
        Article leadArticle = leadArticleId == null ? null : articleById.get(leadArticleId);
        List<AlertCategory> alertCategories = notification.getArticles().stream()
                .map(NotificationArticle::getAlertCategory)
                .distinct()
                .toList();
        return new NotificationSummaryResponse(notification.getExposedNumber(), notification.getKind(),
                notification.getAlertCategory(), alertCategories, notification.getTitle(), toListBody(notification),
                leadArticleId, leadArticle == null ? null : UrgentAlertPolicy.toDisplayTitle(leadArticle),
                notification.getArticles().size(), notification.isPinned(), notification.getCreatedAt(),
                notification.getUpdatedAt(), notification.getPushedAt(), toHighlight(notification, leadArticle, articleById, catalog));
    }

    // 목록용 요약: 공지는 없음, 긴급 알림·아침 요약은 남은 기사로 계산 (#124)
    private static NotificationHighlightResponse toHighlight(Notification notification, Article leadArticle,
                                                             Map<Long, Article> articleById, TagCatalog catalog) {
        if (notification.isNotice()) {
            return null;
        }
        List<Article> articles = notification.getArticles().stream()
                .map(notificationArticle -> articleById.get(notificationArticle.getArticleId()))
                .filter(Objects::nonNull)
                .toList();
        return NotificationHighlightResponse.of(leadArticle, articles, catalog);
    }

    private static Long toLeadArticleId(Notification notification) {
        return notification.getArticles().isEmpty() ? null : notification.getArticles().get(0).getArticleId();
    }

    // 공지는 앞부분만 (목록 미리 보기)
    static String toListBody(Notification notification) {
        return notification.isNotice()
                ? TextTruncation.truncateKeepingSurrogatePairs(notification.getBody(), NOTICE_PREVIEW_LENGTH)
                : notification.getBody();
    }

    private static int toPageSize(Integer pageSize) {
        return PageSizePolicy.toClampedPageSize(pageSize, DEFAULT_PAGE_SIZE, MAXIMUM_PAGE_SIZE);
    }
}
