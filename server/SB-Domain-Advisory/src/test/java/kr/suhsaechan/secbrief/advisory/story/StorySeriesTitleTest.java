package kr.suhsaechan.secbrief.advisory.story;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 연재 제목 판정: 회차 숫자·시리즈 낱말이 있는 접두어만 연재, 일반 말머리·CVE 표기는 제외
 */
class StorySeriesTitleTest {

    @Test
    void extractsSameSeriesKeyRegardlessOfInstallmentNumber() {
        assertThat(StorySeriesTitle.toSeriesKey("[2026 보안 이슈 결산-10] 제목")).isEqualTo("보안이슈결산");
        assertThat(StorySeriesTitle.toSeriesKey("[2026 보안 이슈 결산-11] 다른 제목")).isEqualTo("보안이슈결산");
        assertThat(StorySeriesTitle.toBodyTitle("[2026 보안 이슈 결산-10] 제목")).isEqualTo("제목");
    }

    @Test
    void ignoresGenericLabelsCveBracketsAndPlainTitles() {
        assertThat(StorySeriesTitle.toSeriesKey("[속보] 해킹 피해")).isEmpty();
        assertThat(StorySeriesTitle.toSeriesKey("[CVE-2026-1234] 취약점")).isEmpty();
        assertThat(StorySeriesTitle.toSeriesKey("접두어 없는 제목")).isEmpty();
        assertThat(StorySeriesTitle.toSeriesKey(null)).isEmpty();
        assertThat(StorySeriesTitle.toBodyTitle("접두어 없는 제목")).isEqualTo("접두어 없는 제목");
    }

    @Test
    void sameSeriesWithDifferentBodyTitlesIsDifferentArticle() {
        assertThat(StorySeriesTitle.isDifferentArticleOfSameSeries("[결산-1] 가", "[결산-2] 나")).isTrue();
        assertThat(StorySeriesTitle.isDifferentArticleOfSameSeries("[결산-1] 가", "[결산-1] 가")).isFalse();
        assertThat(StorySeriesTitle.isDifferentArticleOfSameSeries("[결산-1] 가", "[어워드-1] 나")).isFalse();
    }
}
