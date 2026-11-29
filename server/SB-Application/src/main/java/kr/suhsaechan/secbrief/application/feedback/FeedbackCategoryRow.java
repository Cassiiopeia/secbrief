package kr.suhsaechan.secbrief.application.feedback;

import kr.suhsaechan.secbrief.member.feedback.FeedbackCategory;

/**
 * 앱에 주는 제보 종류 1개: 코드, 이름, 설명, 버그 제보 여부 (켜진 것만, 순서대로)
 */
public record FeedbackCategoryRow(String code, String name, String description, boolean isBugReport) {

    public static FeedbackCategoryRow from(FeedbackCategory category) {
        return new FeedbackCategoryRow(category.getCode(), category.getName(), category.getDescription(),
                category.isBugReport());
    }
}
