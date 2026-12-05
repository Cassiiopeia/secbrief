package kr.suhsaechan.secbrief.member.account;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 계정 관심 기술 1개: 종류 + 분류 태그 code (account_interest 1행)
 */
@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountInterest {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InterestKind kind;

    @Column(nullable = false, length = 64)
    private String code;

    public AccountInterest(InterestKind kind, String code) {
        this.kind = kind;
        this.code = code;
    }
}
