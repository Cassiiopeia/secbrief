package kr.suhsaechan.secbrief.advisory.constant;

import java.util.Arrays;
import java.util.List;

/**
 * 기사 종류: 출처가 결정함 (뉴스 매체 / 공식 공지 / 취약점 정보 / 논문)
 * PAPER 는 출처(source.kind) 전용: 논문은 article 이 아니라 paper 표에 저장 (#193)
 */
public enum ArticleKind {
    NEWS,
    ADVISORY,
    VULNERABILITY,
    PAPER;

    /** 기사 표에 들어가는 종류 (논문 출처 제외, 기사 종류 목록·차트용) */
    public static List<ArticleKind> articleKinds() {
        return Arrays.stream(values()).filter(kind -> kind != PAPER).toList();
    }
}
