package kr.suhsaechan.secbrief.advisory.paper.summary;

import java.util.List;

/**
 * 논문 요약 요청 1건: 원문 제목, 학회·학술지, 출처 분야 표시, 초록, 분야 선택지 (초록은 로그에 남기지 않음)
 */
public record PaperSummaryRequest(String title, String venueName, List<String> subjectHints, String abstractText,
                                  List<PaperTopicChoice> topicChoices) {

    public PaperSummaryRequest {
        subjectHints = subjectHints == null ? List.of() : List.copyOf(subjectHints);
        topicChoices = List.copyOf(topicChoices);
    }
}
