package kr.suhsaechan.secbrief.application.admin.notification;

import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 알림 기록 탭 3개 (주소 scope 값 = 소문자 이름): 공통 긴급 알림(알림함 목록에 보임), 기기 전용 알림(관심 기술만 맞은 묶음), 아침 요약 / 탭 이름, 빈 표 문구
 * 공지사항은 공지 화면(/admin/notices)에서 봄
 */
@Getter
@RequiredArgsConstructor
public enum AdminNotificationScope {
    COMMON("공통 긴급 알림", "최근 30일 동안 보낸 긴급 알림이 없어요", "kind = 'ALERT' and push_device_id is null"),
    DEVICE("기기 전용 알림", "최근 30일 동안 보낸 기기 전용 알림이 없어요", "kind = 'ALERT' and push_device_id is not null"),
    DIGEST("아침 요약", "최근 30일 동안 보낸 아침 요약이 없어요", "kind = 'DIGEST'");

    private final String label;
    private final String emptyMessage;
    // notification 표 조건 (고정 문자열, 입력값이 들어가지 않음)
    private final String whereClause;

    /**
     * 주소 값 > 탭 (없거나 모르는 값이면 공통)
     */
    public static AdminNotificationScope fromParameter(String scopeParameter) {
        return Arrays.stream(values())
                .filter(scope -> scope.name().equalsIgnoreCase(scopeParameter))
                .findFirst()
                .orElse(COMMON);
    }

    public String toParameter() {
        return name().toLowerCase();
    }
}
