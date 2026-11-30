package kr.suhsaechan.secbrief.advisory.paper.summary;

import java.util.List;

/**
 * 주간 트렌드 단락 입력: 분야 이름, 이번 주·지난주 논문 수, 요약된 논문 (초록이 아니라 AI 요약만)
 */
public record PaperTrendInput(String topicName, int paperCount, int previousWeekCount, List<PaperTrendPaper> papers) {

    /** 논문 1편 요약: 한국어 제목, 한 줄, 결과 */
    public record PaperTrendPaper(String title, String oneLine, String result) {
    }
}
