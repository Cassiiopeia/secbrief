package kr.suhsaechan.secbrief.advisory.image;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * 이미지 폭 맞춤(없음·작음·사이·큼 > 허용 폭 3개)과 사본 객체 키 (#134)
 */
class ArticleImageWidthPolicyTest {

    @Test
    void servesStoredWidthWhenMissingOrInvalidOrLargerThanNarrowedWidths() {
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(null)).isEqualTo(800);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(0)).isEqualTo(800);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(-5)).isEqualTo(800);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(481)).isEqualTo(800);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(4000)).isEqualTo(800);
    }

    @Test
    void roundsUpToSmallestNarrowedWidth() {
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(1)).isEqualTo(240);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(240)).isEqualTo(240);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(241)).isEqualTo(480);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(400)).isEqualTo(480);
        assertThat(ArticleImageWidthPolicy.toServedWidthPixels(480)).isEqualTo(480);
    }

    @Test
    void narrowedObjectKeySitsBesideStoredObjectKey() {
        String storedObjectKey = ArticleImageObjectKey.toObjectKey(1703L, Instant.parse("2026-11-28T00:00:00Z"));

        assertThat(storedObjectKey).isEqualTo("articles/2026/11/1703.jpg");
        assertThat(ArticleImageObjectKey.toNarrowedObjectKey(storedObjectKey, 240)).isEqualTo("articles/2026/11/1703_w240.jpg");
        assertThat(ArticleImageObjectKey.toNarrowedObjectKey("articles/legacy", 480)).isEqualTo("articles/legacy_w480.jpg");
    }
}
