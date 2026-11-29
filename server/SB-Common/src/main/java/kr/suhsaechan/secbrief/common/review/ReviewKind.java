package kr.suhsaechan.secbrief.common.review;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 검토 큐 종류 1개 (서버 데이터, 행 1개 = 종류 1개): 이름·배지 이름, 근거 이름·단위, 추천 기준, 무시 기한, 근거 보관 기간, 전용 화면
 * 처리 동작은 code 가 같은 ReviewKindHandler 빈
 */
@Entity
@Table(name = "review_kind")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewKind {

    // 공통 목록 화면 주소 접두사 (전용 화면이 없는 종류): /admin/reviews/{code}
    public static final String COMMON_ADMIN_PATH_PREFIX = "/admin/reviews/";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40, unique = true)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    // 배지용 짧은 이름 (예: 주제, 제품, 검색어)
    @Column(nullable = false, length = 40)
    private String shortName;

    @Column(nullable = false, length = 300)
    private String description;

    // 근거 칸 이름·단위 (예: 근거 기사·건, 실패 검색·회)
    @Column(nullable = false, length = 40)
    private String evidenceLabel;

    @Column(nullable = false, length = 10)
    private String evidenceUnit;

    // 근거 수가 이만큼이면 추천 (위에 띄움)
    @Column(nullable = false)
    private int recommendEvidenceCount;

    // 무시 기한 (일), null 이면 영구 무시
    private Integer ignoreDays;

    // 근거 보관 기간 (일), null 이면 계속 보관
    private Integer evidenceRetentionDays;

    // 전용 관리자 화면 (null 이면 공통 목록 화면)
    @Column(length = 200)
    private String adminPath;

    @Column(nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean isEnabled;

    /** 무시 기한 길이 (영구면 빈 값) */
    public Optional<Duration> findIgnoreDuration() {
        return ignoreDays == null ? Optional.empty() : Optional.of(Duration.ofDays(ignoreDays));
    }

    public boolean hasEvidenceRetention() {
        return evidenceRetentionDays != null;
    }

    /** 관리자 화면 주소: 전용 화면 > 공통 목록 */
    public String toAdminPath() {
        return toAdminPath(code, adminPath);
    }

    /** 종류 code·전용 화면 > 관리자 화면 주소 (조회 행도 같이 씀) */
    public static String toAdminPath(String code, String adminPath) {
        return adminPath == null || adminPath.isBlank() ? COMMON_ADMIN_PATH_PREFIX + code : adminPath;
    }
}
