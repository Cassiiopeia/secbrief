package kr.suhsaechan.secbrief.application.account;

import java.util.List;

/**
 * 내 대응 기록: 최근 바꾼 순 목록 (상태별 건수는 앱이 목록에서 셈)
 */
public record CveResponseListResponse(List<CveResponseItemResponse> items) {
}
