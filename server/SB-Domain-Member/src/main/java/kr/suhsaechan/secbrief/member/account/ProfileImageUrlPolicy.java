package kr.suhsaechan.secbrief.member.account;

import java.net.URI;

/**
 * 소셜 프로필 사진 주소: 공급자 토큰 값 > 저장할 https 주소 (#309)
 * 조건 3개: 호스트 있는 http(s), http 는 https 로, 800자 이하. 아니면 null (사진 없음)
 */
public final class ProfileImageUrlPolicy {

    // account.profile_image_url 길이, 카카오 커스텀 토큰 클레임 한도(1000바이트) 안쪽
    public static final int MAXIMUM_LENGTH = 800;
    private static final String SECURE_SCHEME = "https";
    private static final String PLAIN_SCHEME = "http";

    private ProfileImageUrlPolicy() {
    }

    public static String toAcceptedUrl(Object claimValue) {
        if (!(claimValue instanceof String rawUrl) || rawUrl.isBlank()) {
            return null;
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.strip());
        } catch (IllegalArgumentException exception) {
            return null;
        }
        boolean isWebAddress = SECURE_SCHEME.equalsIgnoreCase(uri.getScheme()) || PLAIN_SCHEME.equalsIgnoreCase(uri.getScheme());
        if (!isWebAddress || uri.getHost() == null) {
            return null;
        }
        // 카카오는 http 주소를 주기도 함 (앱은 https 만 불러옴)
        String secureUrl = SECURE_SCHEME + uri.toASCIIString().substring(uri.getScheme().length());
        return secureUrl.length() <= MAXIMUM_LENGTH ? secureUrl : null;
    }
}
