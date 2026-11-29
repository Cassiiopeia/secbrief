package kr.suhsaechan.secbrief.application.feedback;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.image.ArticleImageResizer.ResizedJpegImage;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReport;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReportDraft;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReportRepository;
import kr.suhsaechan.secbrief.member.feedback.StoredFeedbackImage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 제보 접수: 입력 검증 > 속도 제한 > 사진 다시 인코딩 > 사진 올리기 > 제보·사진 행 저장 (실패 시 올린 사진 지움)
 * 사진 올리기는 DB 트랜잭션 밖 (저장소가 느려도 DB 연결을 붙잡지 않게)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackSubmitService {

    private final FeedbackCategoryService feedbackCategoryService;
    private final FeedbackRateLimiter feedbackRateLimiter;
    private final FeedbackImageProcessor feedbackImageProcessor;
    private final FeedbackReportRepository feedbackReportRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public FeedbackSubmitResponse submit(FeedbackSubmitRequest request, List<FeedbackImageUpload> imageUploads) {
        // 요청 검증 (글, 이메일, 설치 id, 종류, 사진 수·크기·형식, 진단)
        FeedbackReportDraft draftWithoutImageCount = toDraft(request, 0);
        FeedbackSubmissionPolicy.requireValidImages(imageUploads);
        feedbackRateLimiter.requireAllowed(draftWithoutImageCount.installationIdHash());

        // 사진 처리 (다시 인코딩은 전부 성공해야 함, 올리기는 실패한 장만 버림)
        Instant receivedAt = clock.instant();
        List<ResizedJpegImage> resizedImages = feedbackImageProcessor.reencodeAll(imageUploads);
        List<StoredFeedbackImage> storedImages = feedbackImageProcessor.storeAll(resizedImages, receivedAt);
        int droppedImageCount = resizedImages.size() - storedImages.size();

        // 저장 (실패하면 올린 사진을 지우고 예외 그대로)
        FeedbackReport savedReport;
        try {
            savedReport = transactionTemplate.execute(status -> {
                FeedbackReport report = FeedbackReport.create(toDraft(request, droppedImageCount), receivedAt);
                report.attachImages(storedImages);
                return feedbackReportRepository.save(report);
            });
        } catch (RuntimeException exception) {
            feedbackImageProcessor.deleteAll(storedImages.stream().map(StoredFeedbackImage::objectKey).toList());
            throw exception;
        }
        log.info("[feedback] received : id={}, category={}, platform={}, appVersion={}, errorCode={}, images={}, dropped={}, diagnostics={}",
                savedReport.getId(), savedReport.getCategoryCode(), savedReport.getPlatform(), savedReport.getAppVersion(),
                savedReport.getErrorCode(), storedImages.size(), droppedImageCount, savedReport.hasDiagnostics());
        return new FeedbackSubmitResponse(savedReport.getId(), storedImages.size());
    }

    // 앱이 보낸 값 > 저장할 값 (검증 실패는 CustomException)
    private FeedbackReportDraft toDraft(FeedbackSubmitRequest request, int droppedImageCount) {
        FeedbackSubmitRequest.AppSummary app = request.app() == null
                ? new FeedbackSubmitRequest.AppSummary(null, null) : request.app();
        FeedbackSubmitRequest.DeviceSummary device = request.device() == null
                ? new FeedbackSubmitRequest.DeviceSummary(null, null, null) : request.device();
        return new FeedbackReportDraft(
                feedbackCategoryService.toSubmittableCategoryCode(request.categoryCode()),
                FeedbackSubmissionPolicy.toValidMessage(request.message()),
                FeedbackSubmissionPolicy.toValidReplyEmail(request.replyEmail()),
                FeedbackSubmissionPolicy.toInstallationIdHash(request.installationId()),
                FeedbackSubmissionPolicy.toPlatform(device.platform()),
                FeedbackSubmissionPolicy.toAppVersion(app.version()),
                FeedbackSubmissionPolicy.toVersionText(app.buildNumber()),
                FeedbackSubmissionPolicy.toVersionText(device.osVersion()),
                FeedbackSubmissionPolicy.toDeviceModel(device.model()),
                FeedbackSubmissionPolicy.toErrorCode(request.errorCode()),
                FeedbackSubmissionPolicy.toScreenPath(request.screenPath()),
                FeedbackSubmissionPolicy.toMaskedDiagnosticsJson(request.diagnostics()),
                droppedImageCount);
    }
}
