package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 학회 페이지 주소 틀 > 올해·내년 주소 ({yyyy} 2026, {yy} 26, 서울 날짜 기준)
 * 틀에 연도 자리가 없으면 주소 1개
 */
public final class ConferenceYearUrls {

    private static final String FOUR_DIGIT_YEAR_PLACEHOLDER = "{yyyy}";
    private static final String TWO_DIGIT_YEAR_PLACEHOLDER = "{yy}";
    // 올해부터 몇 해를 읽는지 (내년 학회 목록이 연말에 먼저 열림)
    private static final int YEAR_COUNT = 2;

    private ConferenceYearUrls() {
    }

    public static List<ConferenceYearUrl> expand(String urlTemplate, Instant now) {
        int currentYear = SeoulCalendar.toSeoulDate(now).getYear();
        if (!hasYearPlaceholder(urlTemplate)) {
            return List.of(new ConferenceYearUrl(currentYear, urlTemplate));
        }
        List<ConferenceYearUrl> yearUrls = new ArrayList<>(YEAR_COUNT);
        for (int year = currentYear; year < currentYear + YEAR_COUNT; year++) {
            String url = urlTemplate
                    .replace(FOUR_DIGIT_YEAR_PLACEHOLDER, String.valueOf(year))
                    .replace(TWO_DIGIT_YEAR_PLACEHOLDER, String.format("%02d", year % 100));
            yearUrls.add(new ConferenceYearUrl(year, url));
        }
        return yearUrls;
    }

    private static boolean hasYearPlaceholder(String urlTemplate) {
        return urlTemplate.contains(FOUR_DIGIT_YEAR_PLACEHOLDER) || urlTemplate.contains(TWO_DIGIT_YEAR_PLACEHOLDER);
    }
}
