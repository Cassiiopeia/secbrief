package kr.suhsaechan.secbrief.application.admin.alertlevel;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.dto.AlertLevelChangeResponse;
import kr.suhsaechan.secbrief.advisory.dto.AlertLevelStatusResponse;

/**
 * 경보 관제판 관리자 화면: 지금 국내 단계(글이 없으면 null), 최근 경보단계 글(제목·판정), 그중 제목에서 단계를 못 읽은 수, 해외 지표 상태, KISA 게시판
 */
public record AdminAlertLevelOverview(AlertLevelStatusResponse current, List<AlertLevelChangeResponse> changes,
                                      long unparsedTitleCount, List<AdminIndicatorStatusRow> indicatorRows,
                                      String sourceUrl) {

    /** 가장 새 경보단계 글의 단계를 제목에서 못 읽었는지 (앱은 단계 없이 제목만 보여 줌) */
    public boolean isLatestLevelUnparsed() {
        return current != null && current.level() == null;
    }
}
