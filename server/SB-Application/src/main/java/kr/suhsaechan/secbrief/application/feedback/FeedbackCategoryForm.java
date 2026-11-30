package kr.suhsaechan.secbrief.application.feedback;

/**
 * 관리자 제보 종류 입력: 이름, 설명, 순서, 켜짐, 버그 제보 여부 (코드는 추가할 때만)
 */
public record FeedbackCategoryForm(String name, String description, int sortOrder, boolean isEnabled,
                                   boolean isBugReport) {

    public static final int MAXIMUM_NAME_LENGTH = 40;
    public static final int MAXIMUM_DESCRIPTION_LENGTH = 200;
}
