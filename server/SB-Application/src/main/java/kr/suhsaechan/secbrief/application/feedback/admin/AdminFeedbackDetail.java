package kr.suhsaechan.secbrief.application.feedback.admin;

import java.util.List;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReport;

/**
 * 관리자 제보 상세 화면 값: 제보, 종류 이름, 사진, 진단 화면 값, 같은 에러 코드 제보, 같은 앱 버전·같은 기기 제보 수
 */
public record AdminFeedbackDetail(FeedbackReport report, String categoryName, List<ImageRow> images,
                                  FeedbackDiagnosticsView diagnostics, List<AdminFeedbackRow> sameErrorCodeRows,
                                  long sameAppVersionCount, long sameDeviceCount) {

    /** 사진 1장: 번호, 순서, 가로·세로, 바이트 수 */
    public record ImageRow(long id, int position, int width, int height, int byteSize) {
    }
}
