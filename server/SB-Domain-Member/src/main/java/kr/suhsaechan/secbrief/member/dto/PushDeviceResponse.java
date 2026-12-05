package kr.suhsaechan.secbrief.member.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import kr.suhsaechan.secbrief.member.constant.AlertCategory;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;
import kr.suhsaechan.secbrief.member.entity.QuietHours;

/**
 * 알림 기기 등록 결과: 서버에 저장된 켠 알림 종류 (enum 선언 순서) + 방해 금지 시간 + 관심 기술 + 받는 방식
 * unlinkKey: 로그인 상태로 계정에 연결한 등록에만 (앱이 보안 저장소에 보관)
 */
public record PushDeviceResponse(List<AlertCategory> enabledAlertCategories, QuietHoursResponse quietHours,
                                 InterestsResponse interests, DigestSettingsResponse digest,
                                 @JsonInclude(JsonInclude.Include.NON_NULL) String unlinkKey) {

    /** 계정 연결 기기에 로그인 토큰 없이 온 요청: 기기의 알림 종류·방해 금지 시간만 (계정 값은 주지 않음, 앱은 가진 값 유지) */
    public static PushDeviceResponse readOnly(List<AlertCategory> enabledAlertCategories, QuietHoursResponse quietHours) {
        return new PushDeviceResponse(enabledAlertCategories, quietHours, null, null);
    }

    /** 해제 키를 내주지 않는 결과 */
    public PushDeviceResponse(List<AlertCategory> enabledAlertCategories, QuietHoursResponse quietHours,
                              InterestsResponse interests, DigestSettingsResponse digest) {
        this(enabledAlertCategories, quietHours, interests, digest, null);
    }

    /** 기기를 지웠을 때: 방해 금지 시간·받는 방식은 넘겨받은 값 그대로 (#119), 관심 기술 없음 (지우는 조건) */
    public static PushDeviceResponse unregistered(QuietHours keptQuietHours, DigestSettingsResponse keptDigest) {
        return new PushDeviceResponse(List.of(), QuietHoursResponse.from(keptQuietHours),
                InterestsResponse.from(AlertInterests.none()), keptDigest);
    }
}
