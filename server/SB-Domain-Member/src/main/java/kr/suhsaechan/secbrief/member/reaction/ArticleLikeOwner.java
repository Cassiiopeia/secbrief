package kr.suhsaechan.secbrief.member.reaction;

/**
 * 좋아요 주인: 계정 번호 또는 설치 id 해시 중 하나만 (로그인 > 계정, 아니면 설치 id)
 */
public record ArticleLikeOwner(Long accountId, String installationIdHash) {

    public ArticleLikeOwner {
        if ((accountId == null) == (installationIdHash == null)) {
            throw new IllegalArgumentException("like owner needs exactly one of account id or installation id hash");
        }
    }

    public static ArticleLikeOwner ofAccount(long accountId) {
        return new ArticleLikeOwner(accountId, null);
    }

    public static ArticleLikeOwner ofInstallation(String installationIdHash) {
        return new ArticleLikeOwner(null, installationIdHash);
    }

    public boolean isAccount() {
        return accountId != null;
    }

    /** 속도 제한 키 (계정 a:번호, 설치 i:해시) */
    public String toRateLimitKey() {
        return isAccount() ? "a:" + accountId : "i:" + installationIdHash;
    }
}
