package kr.suhsaechan.secbrief.common.review;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 처리 버튼 모양 3개 (daisyUI 클래스): PRIMARY 주 동작, OUTLINE 보조 동작, GHOST 무시처럼 가벼운 동작
 */
@Getter
@RequiredArgsConstructor
public enum ReviewButtonTone {
    PRIMARY("btn-primary"),
    OUTLINE("btn-outline"),
    GHOST("btn-ghost");

    private final String buttonClass;
}
