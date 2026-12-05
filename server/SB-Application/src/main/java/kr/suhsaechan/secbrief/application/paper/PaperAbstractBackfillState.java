package kr.suhsaechan.secbrief.application.paper;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 초록 다시 받기 지금 상태 (#225): 판정 순서 = 꺼짐 > 하루 상한 > 요약 대기 > 대상 없음 > 받는 중
 * 쉬는 상태 2개(하루 상한, 요약 대기)만 운영 로그·관리자 화면에서 이유를 구분
 */
@Getter
@RequiredArgsConstructor
public enum PaperAbstractBackfillState {

    DISABLED("꺼짐", false),
    DAILY_LIMIT_REACHED("하루 상한 도달", false),
    WAITING_FOR_SUMMARY("요약 대기로 쉬는 중", false),
    NO_TARGET("다시 받을 논문 없음", false),
    RUNNING("받는 중", true);

    // 관리자 화면 표시 이름 (해요체 문장 앞부분)
    private final String label;
    // 이번 틱에 초록을 받는지
    private final boolean isFetching;
}
