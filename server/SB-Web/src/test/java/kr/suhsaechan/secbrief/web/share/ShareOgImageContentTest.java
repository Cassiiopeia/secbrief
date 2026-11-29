package kr.suhsaechan.secbrief.web.share;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 그림 값 ETag: 같은 값이면 같고, 제목·배지가 바뀌면 달라짐
 */
class ShareOgImageContentTest {

    @Test
    void entityTagChangesOnlyWhenContentChanges() {
        ShareOgImageContent content = new ShareOgImageContent("예시 제목", "원격 접속", "CVSS 9.8", true);

        assertThat(content.toEntityTag()).isEqualTo(new ShareOgImageContent("예시 제목", "원격 접속", "CVSS 9.8", true).toEntityTag());
        assertThat(content.toEntityTag()).isNotEqualTo(new ShareOgImageContent("다른 제목", "원격 접속", "CVSS 9.8", true).toEntityTag());
        assertThat(content.toEntityTag()).isNotEqualTo(new ShareOgImageContent("예시 제목", "원격 접속", "CVSS 9.8", false).toEntityTag());
        assertThat(content.toEntityTag()).startsWith("\"").endsWith("\"");
    }
}
