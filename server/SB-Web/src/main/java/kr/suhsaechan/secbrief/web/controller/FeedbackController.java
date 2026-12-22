package kr.suhsaechan.secbrief.web.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectReader;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.application.feedback.FeedbackCategoryRow;
import kr.suhsaechan.secbrief.application.feedback.FeedbackCategoryService;
import kr.suhsaechan.secbrief.application.feedback.FeedbackImageUpload;
import kr.suhsaechan.secbrief.application.feedback.FeedbackSubmitRequest;
import kr.suhsaechan.secbrief.application.feedback.FeedbackSubmitResponse;
import kr.suhsaechan.secbrief.application.feedback.FeedbackSubmitService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.json.JsonSupport;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 의견 보내기·버그 제보 API (인증 없음, #149): 제보 종류 목록, 제보 접수 (multipart: report JSON 글자 + images 0~3장)
 * report 는 글자 칸으로 받음 (React Native FormData 는 글자 칸에 Content-Type 을 붙이지 못함)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/feedback")
public class FeedbackController {

    // report 칸 최대 길이 (글 2000자 + 진단 256KB 를 넉넉히 담는 크기, 글자 수 기준)
    private static final int MAXIMUM_REPORT_JSON_LENGTH = 320 * 1024;
    // 앱이 나중에 칸을 더해도 이전 서버가 거부하지 않게 모르는 칸은 무시
    private static final ObjectReader REPORT_READER = JsonSupport.OBJECT_MAPPER.readerFor(FeedbackSubmitRequest.class)
            .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private final FeedbackCategoryService feedbackCategoryService;
    private final FeedbackSubmitService feedbackSubmitService;
    private final FeedbackClientRateLimiter feedbackClientRateLimiter;

    @GetMapping("/categories")
    public ApiResponse<List<FeedbackCategoryRow>> findCategories() {
        return ApiResponse.of(feedbackCategoryService.findEnabledCategories());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FeedbackSubmitResponse> submitFeedback(
            @RequestParam("report") String reportJson,
            @RequestPart(name = "images", required = false) List<MultipartFile> images,
            HttpServletRequest servletRequest) {
        feedbackClientRateLimiter.requireAllowed(servletRequest.getRemoteAddr());
        return ApiResponse.of(feedbackSubmitService.submit(toSubmitRequest(reportJson), toImageUploads(images)));
    }

    private static FeedbackSubmitRequest toSubmitRequest(String reportJson) {
        if (reportJson.length() > MAXIMUM_REPORT_JSON_LENGTH) {
            throw new CustomException(ErrorCode.FEEDBACK_DIAGNOSTICS_TOO_LARGE);
        }
        try {
            return REPORT_READER.readValue(reportJson);
        } catch (IOException exception) {
            throw new CustomException(ErrorCode.MESSAGE_NOT_READABLE, "feedback report json");
        }
    }

    // 빈 칸(파일 없이 온 images)은 뺌
    private static List<FeedbackImageUpload> toImageUploads(List<MultipartFile> images) {
        if (images == null) {
            return List.of();
        }
        List<FeedbackImageUpload> imageUploads = new ArrayList<>();
        for (MultipartFile image : images) {
            if (image.isEmpty()) {
                continue;
            }
            try {
                imageUploads.add(new FeedbackImageUpload(image.getContentType(), image.getBytes()));
            } catch (IOException exception) {
                throw new CustomException(ErrorCode.FEEDBACK_IMAGE_INVALID, "unreadable part");
            }
        }
        return imageUploads;
    }
}
