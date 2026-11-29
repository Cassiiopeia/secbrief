package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.application.notification.notice.NoticeImagePaths;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeImageService;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeModalEventService;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeModalListResponse;
import kr.suhsaechan.secbrief.application.notification.notice.NoticeModalQueryService;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.member.constant.NoticeModalEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공지 API 3개 (인증 없음, #130): 앱 실행 시 모달 후보, 공지 이미지 (저장된 JPEG), 모달 집계 1건
 */
@RestController
@RequiredArgsConstructor
public class NoticeController {

    // 이미지 주소에 판(v)이 들어가 올릴 때마다 주소가 바뀜: 1년 (31536000초) 동안 다시 묻지 않게 함
    private static final String IMAGE_CACHE_CONTROL = "public, max-age=31536000, immutable";
    // 모달 후보는 관리자가 바꾸면 바로 반영 (프록시·앱이 담아 두지 않게)
    private static final String MODAL_CACHE_CONTROL = "no-store";

    private final NoticeModalQueryService noticeModalQueryService;
    private final NoticeModalEventService noticeModalEventService;
    private final NoticeImageService noticeImageService;

    /**
     * 모달 후보 (우선순위 순 최대 5건, 없으면 빈 목록): platform IOS·ANDROID, 그 밖·없음은 전체 대상만
     */
    @GetMapping("/api/v1/notices/modal")
    public ResponseEntity<ApiResponse<NoticeModalListResponse>> getModalNotices(
            @RequestParam(required = false) String platform) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, MODAL_CACHE_CONTROL)
                .body(ApiResponse.of(noticeModalQueryService.findModalNotices(platform)));
    }

    /**
     * 공지 이미지 (image/jpeg): 경로는 응답 image.path 가 알려 줌, 없으면 RESOURCE_NOT_FOUND
     */
    @GetMapping(NoticeImagePaths.IMAGE_ROUTE)
    public ResponseEntity<byte[]> getNoticeImage(@PathVariable long noticeId) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .header(HttpHeaders.CACHE_CONTROL, IMAGE_CACHE_CONTROL)
                .body(noticeImageService.readStoredImage(noticeId));
    }

    /**
     * 모달 집계 1건 {event: SHOWN·CLOSED·SNOOZED·CTA_TAPPED} (기기 식별 없음), 모르는 값은 MESSAGE_NOT_READABLE
     */
    @PostMapping("/api/v1/notices/{noticeId}/modal-events")
    public ApiResponse<NoticeModalEventRequest> recordModalEvent(@PathVariable long noticeId,
                                                                 @RequestBody NoticeModalEventRequest eventRequest) {
        noticeModalEventService.record(noticeId, eventRequest.event());
        return ApiResponse.of(eventRequest);
    }

    /**
     * 모달 집계 요청 본문 (응답도 같은 모양으로 돌려줌: 앱 공통 {data} 규약)
     */
    public record NoticeModalEventRequest(NoticeModalEvent event) {
    }
}
