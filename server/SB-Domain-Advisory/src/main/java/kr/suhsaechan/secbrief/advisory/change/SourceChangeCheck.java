package kr.suhsaechan.secbrief.advisory.change;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 변경 추적 실행 기록 1건 (#153): 종류, 범위, 읽은 수·바뀐 기사·새 기사·철회·다시 요약 요청·건너뜀 수, 상태(진행 중 null), 에러 코드
 * 다음 NVD 수정일 범위의 시작은 마지막 성공 기록의 범위 끝
 */
@Entity
@Table(name = "source_change_check")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SourceChangeCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SourceChangeCheckKind checkKind;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private CollectStatus status;

    private Instant windowStart;

    private Instant windowEnd;

    // 이어 읽을 위치: 읽던 기간의 시작, 그 안의 다음 페이지 번호 (이어 읽기를 안 하는 종류는 null)
    private Instant resumeWindowStart;

    private Integer resumeStartIndex;

    @Column(nullable = false)
    private int readCount;

    @Column(nullable = false)
    private int changedArticleCount;

    @Column(nullable = false)
    private int createdArticleCount;

    @Column(nullable = false)
    private int withdrawnCount;

    @Column(nullable = false)
    private int refreshRequestedCount;

    // 사실 값만 바뀌어 다시 요약하지 않은 기사 수 (토큰 아낀 건수)
    @Column(nullable = false)
    private int refreshSkippedCount;

    @Column(length = 64)
    private String errorCode;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant finishedAt;

    public static SourceChangeCheck start(SourceChangeCheckKind checkKind, Instant windowStart, Instant windowEnd,
                                          Instant startedAt) {
        SourceChangeCheck check = new SourceChangeCheck();
        check.checkKind = checkKind;
        check.windowStart = windowStart;
        check.windowEnd = windowEnd;
        check.startedAt = startedAt;
        return check;
    }

    public void keepCheckpoint(Instant resumeWindowStart, int resumeStartIndex) {
        this.resumeWindowStart = resumeWindowStart;
        this.resumeStartIndex = resumeStartIndex;
    }

    public void finishSuccess(SourceChangeCheckCounts counts, Instant finishedAt) {
        applyCounts(counts);
        this.status = CollectStatus.SUCCESS;
        this.finishedAt = finishedAt;
    }

    public void finishFailed(SourceChangeCheckCounts counts, String errorCode, Instant finishedAt) {
        applyCounts(counts);
        this.status = CollectStatus.FAILED;
        this.errorCode = errorCode;
        this.finishedAt = finishedAt;
    }

    public boolean isSuccess() {
        return status == CollectStatus.SUCCESS;
    }

    private void applyCounts(SourceChangeCheckCounts counts) {
        this.readCount = counts.readCount();
        this.changedArticleCount = counts.changedArticleCount();
        this.createdArticleCount = counts.createdArticleCount();
        this.withdrawnCount = counts.withdrawnCount();
        this.refreshRequestedCount = counts.refreshRequestedCount();
        this.refreshSkippedCount = counts.refreshSkippedCount();
    }
}
