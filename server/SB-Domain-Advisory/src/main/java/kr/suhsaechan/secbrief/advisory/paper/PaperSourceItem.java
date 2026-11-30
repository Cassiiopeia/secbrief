package kr.suhsaechan.secbrief.advisory.paper;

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
 * 출처 항목 1건 > 논문 연결 (#193): 다른 출처의 같은 논문에 합친 항목도 남겨 다음 수집에서 중복으로 봄
 */
@Entity
@Table(name = "paper_source_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaperSourceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sourceId;

    @Column(nullable = false, length = 200)
    private String externalId;

    @Column(nullable = false)
    private Long paperId;

    @Column(nullable = false)
    private Instant createdAt;

    public static PaperSourceItem of(Long sourceId, String externalId, Long paperId, Instant createdAt) {
        PaperSourceItem sourceItem = new PaperSourceItem();
        sourceItem.sourceId = sourceId;
        sourceItem.externalId = externalId;
        sourceItem.paperId = paperId;
        sourceItem.createdAt = createdAt;
        return sourceItem;
    }
}
