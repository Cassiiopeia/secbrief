package kr.suhsaechan.secbrief.member.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.member.constant.NoticeImageOrphanReason;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장소에서 지울 공지 이미지 1건: DB 변경과 함께 남기고 저장소 삭제가 끝나면 행 삭제 (실패하면 남아 다시 시도)
 */
@Entity
@Table(name = "notice_image_orphan")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoticeImageOrphan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200, unique = true)
    private String objectKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private NoticeImageOrphanReason reason;

    @Column(nullable = false)
    private Instant recordedAt;

    private Instant lastFailedAt;

    public static NoticeImageOrphan of(String objectKey, NoticeImageOrphanReason reason, Instant recordedAt) {
        NoticeImageOrphan noticeImageOrphan = new NoticeImageOrphan();
        noticeImageOrphan.objectKey = objectKey;
        noticeImageOrphan.reason = reason;
        noticeImageOrphan.recordedAt = recordedAt;
        return noticeImageOrphan;
    }

    public void markDeleteFailed(Instant failedAt) {
        this.lastFailedAt = failedAt;
    }
}
