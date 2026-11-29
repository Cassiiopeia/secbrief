package kr.suhsaechan.secbrief.application.notification.notice;

/**
 * 관리자가 올린 공지 이미지 원본: 바이트 (파일 이름·종류 머리글은 믿지 않고 내용으로 판정)
 */
public record NoticeImageUpload(byte[] originalBytes) {

    public boolean isEmpty() {
        return originalBytes == null || originalBytes.length == 0;
    }
}
