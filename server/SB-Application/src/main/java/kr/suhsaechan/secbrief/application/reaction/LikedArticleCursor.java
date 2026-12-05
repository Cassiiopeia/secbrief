package kr.suhsaechan.secbrief.application.reaction;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.reaction.LikedArticleEntry;

/**
 * 좋아요 목록 다음 쪽 위치: "누른 시각_기사 번호" (같은 시각은 번호로 가름)
 */
record LikedArticleCursor(Instant likedAt, long articleId) {

    private static final String DELIMITER = "_";

    static LikedArticleCursor after(LikedArticleEntry entry) {
        return new LikedArticleCursor(entry.likedAt(), entry.articleId());
    }

    static LikedArticleCursor parse(String cursor) {
        String[] parts = cursor.split(DELIMITER, -1);
        try {
            if (parts.length == 2) {
                return new LikedArticleCursor(Instant.parse(parts[0]), Long.parseLong(parts[1]));
            }
        } catch (DateTimeParseException | NumberFormatException exception) {
            throw new CustomException(ErrorCode.INVALID_CURSOR);
        }
        throw new CustomException(ErrorCode.INVALID_CURSOR);
    }

    String toText() {
        return likedAt + DELIMITER + articleId;
    }
}
