package kr.suhsaechan.secbrief.advisory.ai;

import java.util.List;

/**
 * 제목 분석 1회의 선택지 (호출마다 카탈로그에서): 주제·분야 목록 + 대기 중인 새 이름 후보 (같은 이름을 다시 쓰게, #144)
 * 주제 목록이 비면 주제를 자유 글자로, 분야 목록이 비면 분야를 묻지 않음 (제공자 연동 시험)
 */
public record TitleAnalysisChoices(List<AiCatalogOption> topicOptions, List<AiCatalogOption> fieldOptions,
                                   List<String> pendingTopicNames, List<String> pendingFieldNames) {

    public static TitleAnalysisChoices empty() {
        return new TitleAnalysisChoices(List.of(), List.of(), List.of(), List.of());
    }

    public List<String> topicCodes() {
        return topicOptions.stream().map(AiCatalogOption::code).toList();
    }

    public List<String> fieldCodes() {
        return fieldOptions.stream().map(AiCatalogOption::code).toList();
    }
}
