package kr.suhsaechan.secbrief.application.notification.notice;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.UUID;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 공지 이미지 경로 단일 원본: 저장소 객체 키, 앱·관리자가 부르는 이미지 주소
 * 객체 키 notices/{yyyy}/{MM}/{uuid}.jpg (올린 때마다 새 키), 주소 /api/v1/notices/{번호}/image?v={uuid}
 * 올릴 때마다 v 가 바뀌어 오래 캐시해도 새 이미지가 보임
 */
public final class NoticeImagePaths {

    // NoticeController 이미지 경로 (스프링 경로 변수 모양)
    public static final String IMAGE_ROUTE = "/api/v1/notices/{noticeId}/image";
    // 저장소 안 공지 이미지 앞부분 (기사 이미지 articles/ 와 나눔)
    public static final String OBJECT_KEY_PREFIX = "notices/";
    private static final String OBJECT_KEY_FORMAT = OBJECT_KEY_PREFIX + "%04d/%02d/%s.jpg";
    private static final String IMAGE_PATH_FORMAT = "/api/v1/notices/%d/image?v=%s";
    private static final String OBJECT_KEY_DIRECTORY_SEPARATOR = "/";
    private static final String OBJECT_KEY_EXTENSION = ".jpg";

    private NoticeImagePaths() {
    }

    // 새 객체 키 (올린 시각의 서울 연·월 + 무작위 이름)
    public static String toNewObjectKey(Instant uploadedAt) {
        ZonedDateTime seoulUploadedAt = uploadedAt.atZone(SeoulCalendar.SEOUL);
        return OBJECT_KEY_FORMAT.formatted(seoulUploadedAt.getYear(), seoulUploadedAt.getMonthValue(), UUID.randomUUID());
    }

    /**
     * 공지 번호 + 객체 키 > 이미지 주소 (키가 없으면 null)
     */
    public static String toImagePath(long noticeId, String objectKey) {
        if (objectKey == null) {
            return null;
        }
        String fileName = objectKey.substring(objectKey.lastIndexOf(OBJECT_KEY_DIRECTORY_SEPARATOR) + 1);
        String revision = fileName.endsWith(OBJECT_KEY_EXTENSION)
                ? fileName.substring(0, fileName.length() - OBJECT_KEY_EXTENSION.length())
                : fileName;
        return IMAGE_PATH_FORMAT.formatted(noticeId, revision);
    }
}
