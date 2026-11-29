package kr.suhsaechan.secbrief.application.sourcechange;

/**
 * NVD 기록 1건 반영 결과: 화면 변경 있음, 새로 철회됨, 다시 요약 요청, 사실 값만 바뀌어 다시 요약 건너뜀
 */
public record NvdRecordApplyResult(boolean hasVisibleChange, boolean isNewlyWithdrawn, boolean isRefreshRequested,
                                   boolean isRefreshSkipped) {

    public static final NvdRecordApplyResult UNCHANGED = new NvdRecordApplyResult(false, false, false, false);
}
