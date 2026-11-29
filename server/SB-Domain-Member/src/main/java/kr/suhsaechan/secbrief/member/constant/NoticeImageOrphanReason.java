package kr.suhsaechan.secbrief.member.constant;

/**
 * 지울 공지 이미지가 생긴 이유 3개 (이름이 그대로 DB 값): 공지 삭제, 새 이미지로 교체, 이미지 빼기
 */
public enum NoticeImageOrphanReason {
    NOTICE_DELETED,
    IMAGE_REPLACED,
    IMAGE_REMOVED
}
