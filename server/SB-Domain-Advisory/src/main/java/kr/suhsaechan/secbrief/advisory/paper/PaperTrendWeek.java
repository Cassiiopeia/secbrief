package kr.suhsaechan.secbrief.advisory.paper;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 주간 트렌드 1행 = 주(서울 월요일) x 분야 (#193): 이번 주·지난주 논문 수, AI 단락, 대표 논문, 게시 상태
 * 건수는 늘 앱에 보이고, 단락은 관리자가 게시(PUBLISHED)한 것만 보임
 */
@Entity
@Table(name = "paper_trend_week")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaperTrendWeek extends BaseEntity {

    // 대표 논문 id 구분자 (paper_trend_week.representative_paper_ids)
    private static final String PAPER_ID_DELIMITER = ",";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate weekStartDate;

    @Column(nullable = false, length = 32)
    private String topicCode;

    @Column(nullable = false)
    private int paperCount;

    @Column(nullable = false)
    private int previousWeekCount;

    @Column(columnDefinition = "text")
    private String trendSummary;

    @Column(nullable = false, length = 200)
    private String representativePaperIds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaperTrendStatus status;

    @Column(nullable = false)
    private Instant generatedAt;

    private Instant publishedAt;

    @Column(length = 50)
    private String editedBy;

    public static PaperTrendWeek create(LocalDate weekStartDate, String topicCode, Instant generatedAt) {
        PaperTrendWeek trendWeek = new PaperTrendWeek();
        trendWeek.weekStartDate = weekStartDate;
        trendWeek.topicCode = topicCode;
        trendWeek.status = PaperTrendStatus.DRAFT;
        trendWeek.representativePaperIds = "";
        trendWeek.generatedAt = generatedAt;
        return trendWeek;
    }

    /** 집계 다시 채우기 (건수·대표 논문, 자동 생성 단락): 게시한 단락은 건수만 바꾸고 그대로 둠 */
    public void refreshCounts(int paperCount, int previousWeekCount, List<Long> representativePaperIds, Instant generatedAt) {
        this.paperCount = paperCount;
        this.previousWeekCount = previousWeekCount;
        this.representativePaperIds = representativePaperIds.stream().map(String::valueOf)
                .collect(Collectors.joining(PAPER_ID_DELIMITER));
        this.generatedAt = generatedAt;
    }

    /** 자동 생성 단락 저장 (초안일 때만: 관리자가 고치거나 게시한 단락을 덮지 않음) */
    public void replaceDraftSummary(String trendSummary) {
        if (isDraftSummaryWritable()) {
            this.trendSummary = trendSummary;
        }
    }

    /** 관리자가 단락 고치기 (상태는 그대로) */
    public void editSummary(String trendSummary, String editedBy) {
        this.trendSummary = trendSummary == null || trendSummary.isBlank() ? null : trendSummary.trim();
        this.editedBy = editedBy;
    }

    public void publish(String editedBy, Instant publishedAt) {
        this.status = PaperTrendStatus.PUBLISHED;
        this.editedBy = editedBy;
        this.publishedAt = publishedAt;
    }

    public void hideSummary(String editedBy) {
        this.status = PaperTrendStatus.HIDDEN;
        this.editedBy = editedBy;
    }

    /** 자동 단락을 써도 되는지: 초안 + 관리자가 손대지 않음 (replaceDraftSummary 조건과 같음) */
    public boolean isDraftSummaryWritable() {
        return status == PaperTrendStatus.DRAFT && editedBy == null;
    }

    public boolean hasTrendSummary() {
        return trendSummary != null;
    }

    public boolean isSummaryPublished() {
        return status == PaperTrendStatus.PUBLISHED && trendSummary != null;
    }

    public List<Long> getRepresentativePaperIdList() {
        if (representativePaperIds == null || representativePaperIds.isBlank()) {
            return List.of();
        }
        return Arrays.stream(representativePaperIds.split(PAPER_ID_DELIMITER)).map(Long::valueOf).toList();
    }
}
