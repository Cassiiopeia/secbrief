package kr.suhsaechan.secbrief.advisory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기사의 원문 변경 반영 상태 (article 열 3개): 반영한 원문 수정 시각, 화면에 보일 변경 시각, 철회 시각 (#153)
 * 모두 null 이면 변경 추적이 아직 보지 않은 행
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleSourceChangeState {

    // 반영한 원문의 마지막 수정 시각 (NVD lastModified): 이보다 새롭지 않은 기록은 건너뜀
    @Column(name = "source_modified_at")
    private Instant sourceModifiedAt;

    // 화면에 보일 변경을 마지막으로 반영한 시각 (목록 업데이트 표시, 첫 채우기는 넣지 않음)
    @Column(name = "source_changed_at")
    private Instant sourceChangedAt;

    // 원문 철회 시각 (NVD Rejected)
    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    static ArticleSourceChangeState unchecked() {
        return new ArticleSourceChangeState();
    }

    /** 이 원문 수정 시각이 이미 반영한 것보다 새로운지 (모르는 시각은 새로운 것으로) */
    public boolean isNewerThanApplied(Instant recordModifiedAt) {
        return recordModifiedAt == null || sourceModifiedAt == null || recordModifiedAt.isAfter(sourceModifiedAt);
    }

    public boolean isWithdrawn() {
        return withdrawnAt != null;
    }

    void recordSourceModifiedAt(Instant recordModifiedAt) {
        if (recordModifiedAt != null) {
            this.sourceModifiedAt = recordModifiedAt;
        }
    }

    void markVisibleChange(Instant detectedAt) {
        this.sourceChangedAt = detectedAt;
    }

    void markWithdrawn(Instant detectedAt) {
        if (withdrawnAt == null) {
            this.withdrawnAt = detectedAt;
        }
    }
}
