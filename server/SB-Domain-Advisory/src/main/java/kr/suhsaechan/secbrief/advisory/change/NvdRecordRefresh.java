package kr.suhsaechan.secbrief.advisory.change;

import java.math.BigDecimal;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;

/**
 * NVD 기사 1건의 갱신 계획 (NvdRecordChangePolicy 결과)
 * 화면 변경·첫 채우기 변경, 갱신한 사실 값, 점수 열, 새로 철회됨, 바뀐 제목(같으면 null), 바뀐 요약 입력(안 바뀌면 null),
 * 해시 기준값으로 쓸 지금 요약 입력(설명이 안 바뀌었을 때만, 해시 없는 예전 행용)
 */
public record NvdRecordRefresh(
        List<ArticleValueChange> visibleChanges,
        List<ArticleValueChange> backfillChanges,
        List<SourceFact> refreshedFacts,
        BigDecimal cvssScore,
        String cvssVersion,
        boolean isNewlyWithdrawn,
        String changedTitle,
        String changedSourceText,
        String unchangedSourceText
) {

    public NvdRecordRefresh {
        visibleChanges = List.copyOf(visibleChanges);
        backfillChanges = List.copyOf(backfillChanges);
        refreshedFacts = List.copyOf(refreshedFacts);
    }

    /** 바뀐 것이 하나라도 있는지 (첫 채우기 포함) */
    public boolean hasAnyChange() {
        return !visibleChanges.isEmpty() || !backfillChanges.isEmpty();
    }

    /** 사실 값만 바뀌고 원문 설명은 그대로인지 (다시 요약을 건너뛴 경우로 셈) */
    public boolean isFactOnlyChange() {
        return changedSourceText == null && visibleChanges.stream().anyMatch(change -> change.kind().isFactChange());
    }
}
