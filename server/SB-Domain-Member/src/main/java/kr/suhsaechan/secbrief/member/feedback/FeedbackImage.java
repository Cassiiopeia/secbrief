package kr.suhsaechan.secbrief.member.feedback;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 제보 첨부 사진 1장: 순서, 저장소 객체 키, 다시 인코딩한 JPEG 크기·가로·세로
 */
@Entity
@Table(name = "feedback_image")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FeedbackImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "feedback_report_id", nullable = false)
    private FeedbackReport feedbackReport;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String objectKey;

    @Column(nullable = false)
    private int byteSize;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    static FeedbackImage create(FeedbackReport feedbackReport, int position, StoredFeedbackImage storedImage) {
        FeedbackImage image = new FeedbackImage();
        image.feedbackReport = feedbackReport;
        image.position = position;
        image.objectKey = storedImage.objectKey();
        image.byteSize = storedImage.byteSize();
        image.width = storedImage.width();
        image.height = storedImage.height();
        return image;
    }
}
