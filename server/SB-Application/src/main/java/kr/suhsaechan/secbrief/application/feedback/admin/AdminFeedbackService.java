package kr.suhsaechan.secbrief.application.feedback.admin;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.feedback.FeedbackCategoryService;
import kr.suhsaechan.secbrief.application.feedback.FeedbackImageProcessor;
import kr.suhsaechan.secbrief.application.feedback.FeedbackSubmissionPolicy;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.logging.RequestIdFormat;
import kr.suhsaechan.secbrief.member.feedback.FeedbackCategory;
import kr.suhsaechan.secbrief.member.feedback.FeedbackImage;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReport;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReportRepository;
import kr.suhsaechan.secbrief.member.feedback.FeedbackStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 제보 처리: 목록(조건·상태별 수), 상세(진단 해석·비슷한 제보), 상태·메모 바꾸기, 사진·진단 JSON 내려받기, 새 제보 수
 */
@Service
@RequiredArgsConstructor
public class AdminFeedbackService {

    // 표 한 쪽 행 수
    public static final int PAGE_SIZE = 20;
    // 같은 에러 코드 제보를 보여 줄 수
    private static final int SAME_ERROR_CODE_ROW_LIMIT = 10;
    // 앱 버전 거르기 칸 선택지 수 (최근 제보 순)
    private static final int APP_VERSION_OPTION_LIMIT = 30;

    private final FeedbackReportRepository feedbackReportRepository;
    private final FeedbackCategoryService feedbackCategoryService;
    private final FeedbackImageProcessor feedbackImageProcessor;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminFeedbackListPage search(AdminFeedbackSearch search) {
        Map<String, String> categoryNameByCode = loadCategoryNameByCode();
        // 요청 id 는 진단 JSON 글자 안에서 찾음 (영숫자·- 만 남겨 LIKE 특수문자 차단)
        String requestIdPattern = search.requestId() == null ? null
                : "%" + RequestIdFormat.toSearchableRequestIdText(search.requestId()) + "%";
        Page<AdminFeedbackRow> rowPage = feedbackReportRepository.search(search.status(), search.categoryCode(),
                        search.platform(), search.appVersion(), search.errorCode(), requestIdPattern,
                        PageRequest.of(search.pageIndex(), PAGE_SIZE))
                .map(report -> AdminFeedbackRow.from(report, toCategoryName(categoryNameByCode, report.getCategoryCode())));
        Map<FeedbackStatus, Long> countByStatus = new EnumMap<>(FeedbackStatus.class);
        for (FeedbackStatus status : FeedbackStatus.values()) {
            countByStatus.put(status, feedbackReportRepository.countByStatus(status));
        }
        long totalCount = countByStatus.values().stream().mapToLong(Long::longValue).sum();
        return new AdminFeedbackListPage(rowPage, countByStatus, totalCount, feedbackCategoryService.findAllCategories(),
                feedbackReportRepository.findAppVersions(Limit.of(APP_VERSION_OPTION_LIMIT)));
    }

    @Transactional(readOnly = true)
    public AdminFeedbackDetail findDetail(long feedbackId) {
        FeedbackReport report = findReport(feedbackId);
        Map<String, String> categoryNameByCode = loadCategoryNameByCode();
        List<AdminFeedbackDetail.ImageRow> imageRows = report.getImages().stream()
                .map(image -> new AdminFeedbackDetail.ImageRow(image.getId(), image.getPosition(), image.getWidth(),
                        image.getHeight(), image.getByteSize()))
                .toList();
        List<AdminFeedbackRow> sameErrorCodeRows = report.getErrorCode() == null ? List.of()
                : feedbackReportRepository.findByErrorCodeAndIdNotOrderByCreatedAtDesc(report.getErrorCode(), feedbackId,
                                Limit.of(SAME_ERROR_CODE_ROW_LIMIT)).stream()
                        .map(sameReport -> AdminFeedbackRow.from(sameReport,
                                toCategoryName(categoryNameByCode, sameReport.getCategoryCode())))
                        .toList();
        return new AdminFeedbackDetail(report, toCategoryName(categoryNameByCode, report.getCategoryCode()), imageRows,
                FeedbackDiagnosticsView.parse(report.getDiagnosticsJson()), sameErrorCodeRows,
                feedbackReportRepository.countByAppVersionAndPlatformAndIdNot(report.getAppVersion(), report.getPlatform(), feedbackId),
                feedbackReportRepository.countByInstallationIdHashAndIdNot(report.getInstallationIdHash(), feedbackId));
    }

    /**
     * 상태·메모 바꾸기 > 바뀌기 전 상태 (감사 기록용)
     */
    @Transactional
    public FeedbackStatus changeHandling(long feedbackId, FeedbackStatus status, String memo) {
        FeedbackReport report = findReport(feedbackId);
        FeedbackStatus previousStatus = report.getStatus();
        report.changeHandling(status, FeedbackSubmissionPolicy.toValidMemo(memo), clock.instant());
        return previousStatus;
    }

    /**
     * 사진 1장 JPEG (제보에 붙은 사진만)
     */
    @Transactional(readOnly = true)
    public byte[] readImage(long feedbackId, long imageId) {
        FeedbackImage image = findReport(feedbackId).getImages().stream()
                .filter(candidate -> candidate.getId() == imageId)
                .findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        return feedbackImageProcessor.read(image.getObjectKey());
    }

    /**
     * 진단 JSON 원문 (가린 뒤 저장한 그대로, 없으면 RESOURCE_NOT_FOUND)
     */
    @Transactional(readOnly = true)
    public String findDiagnosticsJson(long feedbackId) {
        FeedbackReport report = findReport(feedbackId);
        if (!report.hasDiagnostics()) {
            throw new CustomException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return report.getDiagnosticsJson();
    }

    @Transactional(readOnly = true)
    public long countNewReports() {
        return feedbackReportRepository.countByStatus(FeedbackStatus.NEW);
    }

    private FeedbackReport findReport(long feedbackId) {
        return feedbackReportRepository.findWithImagesById(feedbackId)
                .orElseThrow(() -> new CustomException(ErrorCode.FEEDBACK_REPORT_NOT_FOUND));
    }

    private Map<String, String> loadCategoryNameByCode() {
        return feedbackCategoryService.findAllCategories().stream()
                .collect(Collectors.toMap(FeedbackCategory::getCode, FeedbackCategory::getName, (first, second) -> first));
    }

    // 종류가 지워졌거나 모르는 코드면 코드 그대로
    private static String toCategoryName(Map<String, String> categoryNameByCode, String categoryCode) {
        return categoryNameByCode.getOrDefault(categoryCode, categoryCode);
    }
}
