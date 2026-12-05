package kr.suhsaechan.secbrief.application.admin.sourcechange;

import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckKind;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;

/**
 * 원문 변경 화면 표시 이름: 실행 종류 4개, 실행 상태 4개(정상·실패·진행 중·중단됨)와 배지 색조
 */
public final class AdminSourceChangeLabels {

    private AdminSourceChangeLabels() {
    }

    /** NVD_BACKFILL·NVD_MODIFIED·EPSS > NVD 전체 대조·NVD 수정분·EPSS */
    public static String ofCheckKind(SourceChangeCheckKind checkKind) {
        return switch (checkKind) {
            case NVD_BACKFILL -> "NVD 전체 대조";
            case NVD_MODIFIED -> "NVD 수정분";
            case EPSS -> "EPSS";
            case NVD_VERSION_RANGE -> "NVD 버전 범위 채우기";
        };
    }

    public static String ofCheckStatus(CollectStatus status, boolean isInterrupted) {
        if (status == null) {
            return isInterrupted ? "중단됨" : "진행 중";
        }
        return status == CollectStatus.SUCCESS ? "정상" : "실패";
    }

    public static String toneOfCheckStatus(CollectStatus status, boolean isInterrupted) {
        if (status == null) {
            return isInterrupted ? "warning" : "info";
        }
        return status == CollectStatus.SUCCESS ? "success" : "error";
    }
}
