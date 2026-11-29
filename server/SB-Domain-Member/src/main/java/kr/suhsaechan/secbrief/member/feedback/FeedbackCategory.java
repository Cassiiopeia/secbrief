package kr.suhsaechan.secbrief.member.feedback;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 제보 종류 1개 (서버 데이터, 앱이 API 로 받음): 코드, 이름, 설명, 순서, 켜짐, 버그 제보 여부, 기본 종류 여부
 */
@Entity
@Table(name = "feedback_category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FeedbackCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32, updatable = false)
    private String code;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean isEnabled;

    @Column(nullable = false)
    private boolean isBugReport;

    @Column(nullable = false)
    private boolean isDefault;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public static FeedbackCategory create(String code, String name, String description, int sortOrder,
                                          boolean isBugReport, Instant createdAt) {
        FeedbackCategory category = new FeedbackCategory();
        category.code = code;
        category.name = name;
        category.description = description;
        category.sortOrder = sortOrder;
        category.isEnabled = true;
        category.isBugReport = isBugReport;
        category.createdAt = createdAt;
        category.updatedAt = createdAt;
        return category;
    }

    public void update(String name, String description, int sortOrder, boolean isEnabled, boolean isBugReport,
                       Instant updatedAt) {
        this.name = name;
        this.description = description;
        this.sortOrder = sortOrder;
        this.isEnabled = isEnabled;
        this.isBugReport = isBugReport;
        this.updatedAt = updatedAt;
    }
}
