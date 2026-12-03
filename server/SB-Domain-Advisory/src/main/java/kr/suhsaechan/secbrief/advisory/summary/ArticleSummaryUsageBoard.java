package kr.suhsaechan.secbrief.advisory.summary;

import org.springframework.stereotype.Component;

/**
 * 기사 요약 오늘 사용량 게시판: 요약 틱이 쓰고 앱 상세(대기 사유)·관리자 화면이 읽음 (#252)
 * 마지막 틱의 값 1개만 들고 있음 (틱은 스레드 하나, 읽는 쪽은 여럿)
 */
@Component
public class ArticleSummaryUsageBoard {

    private volatile ArticleSummaryDailyUsage dailyUsage = ArticleSummaryDailyUsage.notStarted();

    public ArticleSummaryDailyUsage currentDailyUsage() {
        return dailyUsage;
    }

    public void publish(ArticleSummaryDailyUsage dailyUsage) {
        this.dailyUsage = dailyUsage;
    }
}
