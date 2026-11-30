package kr.suhsaechan.secbrief.common.review;

/**
 * "이 대상에 근거 1건" 입력: 종류 code, 대상 키(부르는 쪽이 정규화), 표기(처음 본 것), 나온 곳(종류별 값, 없으면 null), 근거
 */
public record ReviewSignal(String kindCode, String targetKey, String displayName, String origin, ReviewEvidence evidence) {

    public ReviewSignal {
        if (kindCode == null || kindCode.isBlank()) {
            throw new IllegalArgumentException("kind code is required");
        }
        if (targetKey == null || targetKey.isBlank() || targetKey.length() > ReviewItem.MAXIMUM_TARGET_KEY_LENGTH) {
            throw new IllegalArgumentException("target key must be 1.." + ReviewItem.MAXIMUM_TARGET_KEY_LENGTH + " characters");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("display name is required");
        }
    }
}
