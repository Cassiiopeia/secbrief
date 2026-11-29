package kr.suhsaechan.secbrief.web.share;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;

/**
 * 링크 미리보기 그림에 들어가는 값: 제목 + 배지 3종(분야, CVSS, 악용 중) (배지는 없으면 null·false)
 * 같은 값이면 같은 그림 > 값 해시를 ETag 로 씀
 */
public record ShareOgImageContent(String title, String topicLabel, String cvssLabel, boolean isKev) {

    // 기사가 없을 때 그림 문구
    static final String DEFAULT_TITLE = "보안 뉴스·취약점 소식을 한국어로 한 줄 요약해요";
    // 그림 모양을 바꾸면 올림 (값이 같아도 캐시된 옛 그림을 다시 받게)
    private static final String LAYOUT_VERSION = "1";
    private static final int ETAG_HEX_LENGTH = 24;

    public static ShareOgImageContent from(ArticleSharePreview article) {
        return new ShareOgImageContent(article.title(), article.topicLabel(),
                ArticleSharePageView.toCvssLabel(article.cvssScore()), article.isKev());
    }

    public static ShareOgImageContent defaultContent() {
        return new ShareOgImageContent(DEFAULT_TITLE, null, null, false);
    }

    public boolean hasBadges() {
        return topicLabel != null || cvssLabel != null || isKev;
    }

    /** 값 > 강한 ETag ("{해시 24자}") */
    public String toEntityTag() {
        String fingerprint = String.join("\u001F", LAYOUT_VERSION, title, String.valueOf(topicLabel),
                String.valueOf(cvssLabel), String.valueOf(isKev));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(fingerprint.getBytes(StandardCharsets.UTF_8));
            return "\"" + HexFormat.of().formatHex(digest).substring(0, ETAG_HEX_LENGTH) + "\"";
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
