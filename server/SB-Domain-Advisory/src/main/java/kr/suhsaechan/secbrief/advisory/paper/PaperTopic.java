package kr.suhsaechan.secbrief.advisory.paper;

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
 * 논문 연구 분야 1개 (#193): 바뀌지 않는 code·이름·AI 설명·보이는지·순서
 * 앱 분야 칩, AI 분야 선택지, 알림 구독 분야의 원본 (OTHER 는 숨길 수 없음)
 */
@Entity
@Table(name = "paper_topic")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaperTopic extends BaseEntity {

    // 분류할 수 없는 논문의 분야 (숨김·삭제 불가)
    public static final String OTHER_CODE = "OTHER";
    // paper_topic 열 길이
    public static final int MAXIMUM_CODE_LENGTH = 32;
    public static final int MAXIMUM_NAME_LENGTH = 50;
    public static final int MAXIMUM_AI_DESCRIPTION_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = MAXIMUM_CODE_LENGTH, unique = true)
    private String code;

    @Column(nullable = false, length = MAXIMUM_NAME_LENGTH)
    private String name;

    // AI 지시문에 싣는 뜻 (영어 한 줄)
    @Column(nullable = false, length = MAXIMUM_AI_DESCRIPTION_LENGTH)
    private String aiDescription;

    @Column(nullable = false)
    private boolean isVisible;

    @Column(nullable = false)
    private int displayOrder;

    public static PaperTopic create(String code, String name, String aiDescription, int displayOrder) {
        PaperTopic paperTopic = new PaperTopic();
        paperTopic.code = code;
        paperTopic.isVisible = true;
        paperTopic.update(name, aiDescription, displayOrder);
        return paperTopic;
    }

    /** 이름·AI 설명·순서 교체 (code 는 바뀌지 않음) */
    public void update(String name, String aiDescription, int displayOrder) {
        this.name = name;
        this.aiDescription = aiDescription == null ? "" : aiDescription;
        this.displayOrder = displayOrder;
    }

    public void changeVisible(boolean isVisible) {
        this.isVisible = isVisible;
    }

    public boolean isOther() {
        return OTHER_CODE.equals(code);
    }
}
