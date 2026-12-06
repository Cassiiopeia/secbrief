package kr.suhsaechan.secbrief.application.admin.account;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.account.AccountProvider;

/**
 * 최근 가입 계정 목록 1행: 계정 번호, 공급자, 가입·마지막 접속 시각, 저장·좋아요·읽음 수
 * 이름·이메일·Firebase uid 는 담지 않음
 */
public record AdminRecentAccountRow(long accountId, AccountProvider provider, Instant createdAt, Instant lastSeenAt,
                                    long savedArticleCount, long likedArticleCount, long readArticleCount) {
}
