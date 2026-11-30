package kr.suhsaechan.secbrief.application.paper;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.paper.Paper;

/**
 * 논문 묶음 알림 규칙 (#193): 담을 논문 고르기(지난 7일 수집 + 구독 분야, 최대 10편), 알림 제목·본문
 */
public final class PaperDigestPolicy {

    // 묶음에 담는 논문 범위 (수집 시각), 최대 편수, 본문에 싣는 제목 수
    public static final Duration CANDIDATE_COLLECTED_WITHIN = Duration.ofDays(7);
    public static final int MAXIMUM_PAPER_COUNT = 10;
    static final int CANDIDATE_READ_LIMIT = 300;
    private static final int BODY_TITLE_COUNT = 2;

    private PaperDigestPolicy() {
    }

    /** 구독 분야에 맞는 논문 앞에서 최대 10편 (구독 분야가 비어 있으면 모든 분야) */
    public static List<Paper> selectPapers(List<Paper> candidates, Set<String> subscribedTopicCodes) {
        return candidates.stream()
                .filter(paper -> subscribedTopicCodes.isEmpty() || subscribedTopicCodes.contains(paper.getTopicCode()))
                .limit(MAXIMUM_PAPER_COUNT)
                .toList();
    }

    public static String toTitle(List<Paper> papers) {
        return "이번 주 새 보안 논문 " + papers.size() + "편";
    }

    /** 본문: 앞 2편 제목 + 나머지 편수 */
    public static String toBody(List<Paper> papers) {
        String leadTitles = String.join(" · ", papers.stream().limit(BODY_TITLE_COUNT).map(Paper::getDisplayTitle).toList());
        int remainingCount = papers.size() - BODY_TITLE_COUNT;
        return remainingCount > 0 ? leadTitles + " 외 " + remainingCount + "편" : leadTitles;
    }
}
