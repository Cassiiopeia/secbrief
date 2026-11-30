package kr.suhsaechan.secbrief.application.admin.paper;

/**
 * 연구 분야 1행: code, 이름, AI 설명, 보이는지, 순서, 논문 수, 기타 분야인지(숨길 수 없음)
 */
public record AdminPaperTopicRow(
        long id,
        String code,
        String name,
        String aiDescription,
        boolean isVisible,
        int displayOrder,
        long paperCount,
        boolean isOther
) {
}
