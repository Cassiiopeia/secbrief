package kr.suhsaechan.secbrief.application.admin.account;

import java.time.Instant;
import java.time.LocalDate;
import kr.suhsaechan.secbrief.member.account.AccountProvider;

/**
 * 앱 계정 1개 상세 (계정 번호로만 찾음): 가입·마지막 접속, 공급자, 저장·관심 기술·읽음·좋아요·대응 기록·연결 기기 수, Firebase uid, 삭제 예정일
 * 이름·이메일은 서버에 없음
 */
public record AdminAppAccountDetail(long accountId, AccountProvider provider, Instant createdAt, Instant lastSeenAt,
                                    LocalDate scheduledDeletionDate, long savedArticleCount, int interestCount,
                                    long readArticleCount, long likeCount, long linkedPushDeviceCount,
                                    String firebaseUid, long cveResponseCount) {
}
