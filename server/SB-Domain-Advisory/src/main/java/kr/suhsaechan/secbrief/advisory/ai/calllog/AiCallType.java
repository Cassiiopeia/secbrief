package kr.suhsaechan.secbrief.advisory.ai.calllog;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * AI 호출 용도 (ai_call_log.call_type 값 = 이름): 화면 표시 이름
 */
@Getter
@RequiredArgsConstructor
public enum AiCallType {
    TITLE_ANALYSIS("제목 분석"),
    // 한자가 섞인 번역 제목 고쳐 쓰기 (제목 분석 뒤 1회, #87)
    TITLE_TRANSLATION_REPAIR("제목 번역 고쳐 쓰기"),
    SUMMARY("요약"),
    // 검증에 걸린 요약 초안 고쳐 쓰기 (요약 시도마다 최대 1회, 고쳐 쓰기 비율 = 이 호출 수 / 요약 호출 수, #129)
    SUMMARY_REPAIR("요약 고쳐 쓰기"),
    // 논문 초록 요약·고쳐 쓰기, 주간 연구 트렌드 단락 (#193)
    PAPER_SUMMARY("논문 요약"),
    PAPER_SUMMARY_REPAIR("논문 요약 고쳐 쓰기"),
    PAPER_TITLE_CLASSIFICATION("논문 제목 분류"),
    PAPER_TREND("논문 트렌드"),
    // 검증에 걸린 트렌드 단락 고쳐 쓰기 (단락마다 최대 1회, #213)
    PAPER_TREND_REPAIR("논문 트렌드 고쳐 쓰기");

    private final String label;
}
