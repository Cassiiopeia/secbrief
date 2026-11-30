package kr.suhsaechan.secbrief.advisory.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기사 주제 1개 (#144): 바뀌지 않는 code(article.topic 값)·이름·짧은 이름·AI 설명·별칭·보이는지·순서
 * AI 선택지와 앱 주제 목록의 원본 (스냅샷에는 CatalogTagKind.TOPIC 으로 실림)
 */
@Entity
@Table(name = "catalog_topic")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogTopic extends BaseEntity {

    public static final int MAXIMUM_AI_DESCRIPTION_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ArticleTopicCode.CODE_PATTERN
    @Column(nullable = false, length = 32, unique = true)
    private String code;

    @Column(nullable = false, length = CatalogTag.MAXIMUM_NAME_LENGTH)
    private String name;

    @Column(nullable = false, length = CatalogTag.MAXIMUM_SHORT_NAME_LENGTH)
    private String shortName;

    // AI 지시문에 싣는 뜻 (영어 한 줄)
    @Column(nullable = false, length = MAXIMUM_AI_DESCRIPTION_LENGTH)
    private String aiDescription;

    // 별칭: 쉼표 구분 (새 주제 이름이 여기와 같으면 이 주제로)
    @Column(nullable = false, columnDefinition = "text")
    private String matchTerms;

    @Column(nullable = false)
    private boolean isVisible;

    @Column(nullable = false)
    private int displayOrder;

    /** 새 주제 (보이는 상태) */
    public static CatalogTopic create(String code, CatalogTopicContent content) {
        CatalogTopic catalogTopic = new CatalogTopic();
        catalogTopic.code = code;
        catalogTopic.isVisible = true;
        catalogTopic.update(content);
        return catalogTopic;
    }

    /** 내용 교체 (code 는 바뀌지 않음) */
    public void update(CatalogTopicContent content) {
        this.name = content.name();
        this.shortName = content.shortName();
        this.aiDescription = content.aiDescription() == null ? "" : content.aiDescription();
        this.matchTerms = content.matchTerms() == null ? "" : content.matchTerms();
        this.displayOrder = content.displayOrder();
    }

    /** 별칭 1개 더하기 (이미 있으면 그대로) */
    public void addMatchTerm(String term) {
        this.matchTerms = CatalogTermMatcher.appendTerm(matchTerms, term);
    }

    public void changeVisible(boolean isVisible) {
        this.isVisible = isVisible;
    }
}
